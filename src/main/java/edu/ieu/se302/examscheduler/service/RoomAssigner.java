package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Student;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Assigns classrooms to the courses scheduled in a single time slot.
 *
 * <p>Rules (FR16, Design Document 9.6): a room never holds more students than
 * its capacity, a room is used by at most one course in a slot, a course may
 * use several rooms, and every enrolled student gets exactly one room.</p>
 *
 * <p>The method first runs a fast first-fit-decreasing packing. Because a
 * greedy packing can miss a valid assignment when capacities are tight, it
 * then falls back to an exact backtracking search over room subsets, bounded
 * by {@link #FALLBACK_NODE_LIMIT} so that one slot can never stall the
 * scheduler.</p>
 *
 * <p>The class is stateless and thread-safe.</p>
 *
 * <p>Design Document: Section 5.2, 9.6 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class RoomAssigner {

    /** Upper bound on the nodes the exact fallback may visit for one slot. */
    static final int FALLBACK_NODE_LIMIT = 20_000;

    /** Smallest capacity first, ties by room ID. */
    private static final Comparator<Classroom> BY_CAPACITY_ASC =
            Comparator.comparingInt(Classroom::getCapacity)
                    .thenComparing(Classroom::getRoomId, Comparator.nullsLast(Comparator.naturalOrder()));

    /** Largest capacity first, ties by room ID. */
    private static final Comparator<Classroom> BY_CAPACITY_DESC =
            Comparator.comparingInt(Classroom::getCapacity).reversed()
                    .thenComparing(Classroom::getRoomId, Comparator.nullsLast(Comparator.naturalOrder()));

    /** Largest enrolment first, ties by course code. */
    private static final Comparator<Course> BY_SIZE_DESC =
            Comparator.comparingInt(Course::getEnrollmentCount).reversed()
                    .thenComparing(Course::getCourseCode, Comparator.nullsLast(Comparator.naturalOrder()));

    /**
     * Attempts to assign classrooms for all courses in a single slot.
     *
     * @param coursesInSlot     courses that need rooms in this slot
     * @param classrooms        all available classrooms
     * @param sameBlockAndFloor if {@code true}, all rooms of the same
     *                          <em>exam</em> must share building block and
     *                          floor (OFR1); different exams of the slot may
     *                          use different blocks
     * @param preference        room-selection strategy ({@code null} means
     *                          {@link RoomPreference#MIN_WASTE})
     * @return an {@link Optional} containing a {@link SlotAllocation} on
     *         success, or empty if no feasible assignment exists
     */
    public Optional<SlotAllocation> assignSlot(List<Course> coursesInSlot,
                                               List<Classroom> classrooms,
                                               boolean sameBlockAndFloor,
                                               RoomPreference preference) {
        return assignSlot(coursesInSlot, classrooms, sameBlockAndFloor, preference, null);
    }

    /**
     * Same as {@link #assignSlot(List, List, boolean, RoomPreference)} but sets
     * {@code limitHit[0] = true} when the exact fallback search was cut short by
     * {@link #FALLBACK_NODE_LIMIT} (A06: distinguish "capped" from "proven impossible").
     * Pass {@code null} for {@code limitHit} to get the same behaviour as the
     * four-argument overload.
     */
    Optional<SlotAllocation> assignSlot(List<Course> coursesInSlot,
                                        List<Classroom> classrooms,
                                        boolean sameBlockAndFloor,
                                        RoomPreference preference,
                                        boolean[] limitHit) {
        return assignSlot(coursesInSlot, classrooms, sameBlockAndFloor, preference, limitHit, () -> false);
    }

    Optional<SlotAllocation> assignSlot(List<Course> coursesInSlot, List<Classroom> classrooms,
                                        boolean sameBlockAndFloor, RoomPreference preference,
                                        boolean[] limitHit, BooleanSupplier stopped) {
        RoomPreference pref = preference == null ? RoomPreference.MIN_WASTE : preference;
        if (coursesInSlot == null || coursesInSlot.isEmpty()) {
            return Optional.of(new SlotAllocation());
        }
        List<Classroom> rooms = classrooms == null ? List.of() : classrooms;
        if (!roomsSuffice(coursesInSlot, rooms)) return Optional.empty();

        List<Course> ordered = new ArrayList<>(coursesInSlot);
        ordered.sort(BY_SIZE_DESC);

        // Pass 1: first-fit decreasing
        List<Classroom> free = new ArrayList<>(rooms);
        free.sort(BY_CAPACITY_ASC);
        Map<Course, List<Classroom>> chosenRooms = new LinkedHashMap<>();
        boolean greedyOk = true;
        for (Course c : ordered) {
            if (stopped.getAsBoolean()) return Optional.empty();
            List<Classroom> chosen = pickRooms(c.getEnrollmentCount(), free, sameBlockAndFloor, pref);
            if (chosen == null) {
                greedyOk = false;
                break;
            }
            free.removeAll(chosen);
            chosenRooms.put(c, chosen);
        }

        // Pass 2: exact fallback
        if (!greedyOk) {
            Fallback f = new Fallback(ordered, sameBlockAndFloor, stopped);
            List<Classroom> fallbackFree = new ArrayList<>(rooms);
            fallbackFree.sort(BY_CAPACITY_DESC);
            boolean found = assignCourse(f, 0, fallbackFree);
            if (!found) {
                // A06: distinguish node-cap from proven impossible
                if (f.limited && limitHit != null) {
                    limitHit[0] = true;
                }
                return Optional.empty();
            }
            chosenRooms = f.chosen;
        }

        Map<Course, List<ExamAssignment>> result = new LinkedHashMap<>();
        for (Course c : coursesInSlot) {
            result.put(c, distribute(c.getEnrolledStudents(), chosenRooms.get(c)));
        }
        return Optional.of(new SlotAllocation(result));
    }

    /**
     * Returns {@code true} if the total capacity of {@code classrooms} is
     * sufficient to seat all students in {@code coursesInSlot}.
     *
     * <p>This is a necessary condition only: it ignores the rule that a room
     * may not be shared by two courses.</p>
     */
    public boolean roomsSuffice(List<Course> coursesInSlot,
                                List<Classroom> classrooms) {
        if (coursesInSlot == null || coursesInSlot.isEmpty()) return true;
        if (classrooms == null) return false;
        long need = 0;
        for (Course c : coursesInSlot) need += c.getEnrollmentCount();
        long capacity = 0;
        for (Classroom r : classrooms) capacity += r.getCapacity();
        return need <= capacity;
    }

    // =========================================================================
    // Greedy pass
    // =========================================================================

    /**
     * Picks the rooms for one course from {@code free} (Algorithm 9.6,
     * pickRooms). Returns {@code null} if no group of rooms can seat
     * {@code need} students.
     */
    private List<Classroom> pickRooms(int need, List<Classroom> free,
                                      boolean sameBlock, RoomPreference pref) {
        if (need <= 0) return new ArrayList<>();

        for (List<Classroom> g : groups(free, sameBlock)) {
            if (totalCapacity(g) < need) continue;

            // One room: fewest rooms and least waste
            Classroom single = smallestCovering(g, need, List.of());
            if (single != null) return new ArrayList<>(List.of(single));

            // Several rooms: largest first until the need is covered
            List<Classroom> byDesc = new ArrayList<>(g);
            byDesc.sort(BY_CAPACITY_DESC);
            List<Classroom> chosen = new ArrayList<>();
            long sum = 0;
            for (Classroom r : byDesc) {
                chosen.add(r);
                sum += r.getCapacity();
                if (sum >= need) break;
            }
            if (pref == RoomPreference.MIN_WASTE && chosen.size() > 1) {
                // Replace the last room by the smallest remaining room that still covers.
                Classroom last = chosen.remove(chosen.size() - 1);
                long rest = sum - last.getCapacity();
                Classroom better = smallestCovering(g, Math.toIntExact(need - rest), chosen);
                chosen.add(better != null ? better : last);
            }
            return chosen;
        }
        return null;
    }

    /**
     * Splits {@code free} into groups. Without OFR1 there is one group.
     * With OFR1, rooms are grouped by (building block, floor); a room
     * without location data forms a group of its own, so it can still seat
     * a course alone. Groups are returned largest total capacity first.
     */
    private static List<List<Classroom>> groups(List<Classroom> free, boolean sameBlock) {
        List<List<Classroom>> result = new ArrayList<>();
        if (!sameBlock) {
            result.add(free);
            return result;
        }
        Map<String, List<Classroom>> byKey = new LinkedHashMap<>();
        for (Classroom r : free) {
            String block = r.getBuildingBlock();
            if (block == null || block.isBlank()) {
                List<Classroom> alone = new ArrayList<>();
                alone.add(r);
                result.add(alone);
            } else {
                byKey.computeIfAbsent(block + "\u0000" + r.getFloor(), k -> new ArrayList<>()).add(r);
            }
        }
        result.addAll(byKey.values());
        result.sort(Comparator.comparingLong(RoomAssigner::totalCapacity).reversed()
                .thenComparing(g -> g.get(0).getRoomId(), Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    /** Smallest room in {@code g}, not in {@code excluded}, with capacity ≥ {@code need}. */
    private static Classroom smallestCovering(List<Classroom> g, int need, List<Classroom> excluded) {
        Classroom best = null;
        for (Classroom r : g) {
            if (r.getCapacity() < need || excluded.contains(r)) continue;
            if (best == null || BY_CAPACITY_ASC.compare(r, best) < 0) best = r;
        }
        return best;
    }

    private static long totalCapacity(List<Classroom> rooms) {
        long sum = 0;
        for (Classroom r : rooms) sum += r.getCapacity();
        return sum;
    }

    // =========================================================================
    // Exact fallback
    // =========================================================================

    /** Mutable state of one fallback search. */
    private static final class Fallback {
        final List<Course> courses;
        final boolean sameBlock;
        final Map<Course, List<Classroom>> chosen = new LinkedHashMap<>();
        final BooleanSupplier stopped;
        boolean limited;
        int nodes;

        boolean exhausted() {
            limited |= ++nodes > FALLBACK_NODE_LIMIT || stopped.getAsBoolean();
            return limited;
        }

        Fallback(List<Course> courses, boolean sameBlock, BooleanSupplier stopped) {
            this.stopped = stopped;
            this.courses = courses;
            this.sameBlock = sameBlock;
        }
    }

    private boolean assignCourse(Fallback f, int index, List<Classroom> free) {
        if (index == f.courses.size()) return true;
        if (f.exhausted()) return false;

        // Prune: the remaining courses must fit into the remaining capacity.
        long remainingNeed = 0;
        for (int i = index; i < f.courses.size(); i++) remainingNeed += f.courses.get(i).getEnrollmentCount();
        long slack = totalCapacity(free) - remainingNeed;
        if (slack < 0) return false;

        Course c = f.courses.get(index);
        int need = c.getEnrollmentCount();
        if (need <= 0) {
            f.chosen.put(c, new ArrayList<>());
            if (assignCourse(f, index + 1, free)) return true;
            f.chosen.remove(c);
            return false;
        }

        for (List<Classroom> g : groups(free, f.sameBlock)) {
            if (totalCapacity(g) < need) continue;
            List<Classroom> byDesc = new ArrayList<>(g);
            byDesc.sort(BY_CAPACITY_DESC);
            long[] suffix = new long[byDesc.size() + 1];
            for (int i = byDesc.size() - 1; i >= 0; i--) suffix[i] = suffix[i + 1] + byDesc.get(i).getCapacity();
            if (trySubsets(f, index, free, byDesc, suffix, 0, 0, need, slack, new ArrayList<>())) return true;
            if (f.limited) return false;
        }
        return false;
    }

    /**
     * Enumerates subsets of {@code rooms} (largest first) whose capacity
     * first reaches {@code need}, and recurses into the next course for each.
     */
    private boolean trySubsets(Fallback f, int index, List<Classroom> free,
                               List<Classroom> rooms, long[] suffix,
                               int pos, long sum, int need, long slack, List<Classroom> picked) {
        if (sum >= need) {
            List<Classroom> rest = new ArrayList<>(free);
            rest.removeAll(picked);
            f.chosen.put(f.courses.get(index), new ArrayList<>(picked));
            if (assignCourse(f, index + 1, rest)) return true;
            f.chosen.remove(f.courses.get(index));
            return false;
        }
        if (f.exhausted()) return false;
        // Within one location group, equal capacities are interchangeable. Never consume
        // more spare seats than the remaining exams can afford to lose.
        for (int i = pos; i < rooms.size(); i++) {
            if (sum + suffix[i] < need || f.limited) break;
            Classroom room = rooms.get(i);
            if (i > pos && room.getCapacity() == rooms.get(i - 1).getCapacity()) continue;
            long next = sum + room.getCapacity();
            if (next > need + slack) continue;
            picked.add(room);
            if (trySubsets(f, index, free, rooms, suffix, i + 1, next, need, slack, picked)) return true;
            picked.removeLast();
        }
        return false;
    }

    /**
     * Seats the students (sorted by student ID) into the chosen rooms,
     * largest room first, filling each room in turn. Rooms that receive no
     * student are left out, so every returned assignment is non-empty.
     */
    private static List<ExamAssignment> distribute(List<Student> students, List<Classroom> chosen) {
        List<ExamAssignment> result = new ArrayList<>();
        if (chosen == null || students == null || students.isEmpty()) return result;

        List<Student> sorted = new ArrayList<>(students);
        sorted.sort(Comparator.comparing(Student::getStudentId, Comparator.nullsLast(Comparator.naturalOrder())));
        List<Classroom> rooms = new ArrayList<>(chosen);
        rooms.sort(BY_CAPACITY_DESC);

        int i = 0;
        for (Classroom room : rooms) {
            if (i >= sorted.size()) break;
            int k = Math.min(room.getCapacity(), sorted.size() - i);
            if (k <= 0) continue;
            ExamAssignment a = new ExamAssignment(room);
            a.getAssignedStudents().addAll(sorted.subList(i, i + k));
            result.add(a);
            i += k;
        }
        if (i < sorted.size()) {
            // Cannot happen when the rooms cover the need; guard against silent data loss.
            throw new IllegalStateException("Chosen rooms cannot seat all students of the course");
        }
        return result;
    }
}
