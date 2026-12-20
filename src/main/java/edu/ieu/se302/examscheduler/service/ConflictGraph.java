package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Graph whose nodes are courses; two courses are connected by an edge when
 * they share at least one enrolled student (i.e. they cannot be scheduled
 * in the same time slot).
 *
 * <p>The weight of an edge is the number of students the two courses share.
 * Nodes are kept in insertion order so that every algorithm that walks the
 * graph is deterministic.</p>
 *
 * <p>Instances are created by {@link ConflictGraphBuilder}; the graph is
 * read-only for everybody else.</p>
 *
 * <p>Design Document: Section 5.2, 9.3 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class ConflictGraph {

    /** Number of highest-degree start courses tried by {@link #greedyClique()}. */
    static final int CLIQUE_START_COURSES = 20;

    /** Adjacency: course -> (neighbour -> number of shared students). */
    private final Map<Course, Map<Course, Integer>> adjacency = new LinkedHashMap<>();

    /** Creates an empty graph. Use {@link ConflictGraphBuilder#build} to fill it. */
    public ConflictGraph() {
    }

    // -------------------------------------------------------------------------
    // Construction (package-private, used by ConflictGraphBuilder)
    // -------------------------------------------------------------------------

    /** Adds {@code c} as a node without edges (no-op if already present). */
    void addNode(Course c) {
        adjacency.computeIfAbsent(c, k -> new LinkedHashMap<>());
    }

    /**
     * Adds {@code w} to the weight of the edge between {@code a} and
     * {@code b}; the first call creates the edge. Self-loops are ignored.
     */
    void addWeight(Course a, Course b, int w) {
        if (a == b) return;
        addNode(a);
        addNode(b);
        adjacency.get(a).merge(b, w, Integer::sum);
        adjacency.get(b).merge(a, w, Integer::sum);
    }

    // -------------------------------------------------------------------------
    // Queries
    // -------------------------------------------------------------------------

    /** Returns all courses of the graph in insertion order (read-only). */
    public List<Course> courses() {
        return Collections.unmodifiableList(new ArrayList<>(adjacency.keySet()));
    }

    /**
     * Returns all courses that conflict with {@code c} (share at least one
     * student). Returns an empty set for a course that is not in the graph.
     */
    public Set<Course> neighbours(Course c) {
        Map<Course, Integer> n = adjacency.get(c);
        if (n == null) return Collections.emptySet();
        return Collections.unmodifiableSet(new LinkedHashSet<>(n.keySet()));
    }

    /**
     * Returns the degree (number of neighbours) of course {@code c}.
     */
    public int degree(Course c) {
        Map<Course, Integer> n = adjacency.get(c);
        return n == null ? 0 : n.size();
    }

    /**
     * Returns the number of students enrolled in both {@code a} and
     * {@code b}.
     */
    public int sharedStudents(Course a, Course b) {
        Map<Course, Integer> n = adjacency.get(a);
        if (n == null) return 0;
        return n.getOrDefault(b, 0);
    }

    /**
     * Returns {@code true} if {@code a} and {@code b} share at least one
     * student.
     */
    public boolean areInConflict(Course a, Course b) {
        return sharedStudents(a, b) > 0;
    }

    /**
     * Returns a greedy clique — a maximal set of mutually conflicting courses.
     * Used as a lower bound on the number of slots required.
     *
     * <p>Algorithm 9.3: for each of the {@value #CLIQUE_START_COURSES}
     * courses with the highest degree, start a clique with it and add its
     * neighbours (highest degree first) that are adjacent to every course
     * already in the clique. The largest clique found is returned. It is
     * a valid clique, but not necessarily the largest one in the graph.</p>
     */
    public List<Course> greedyClique() {
        return greedyClique(() -> false);
    }

    List<Course> greedyClique(java.util.function.BooleanSupplier stopped) {
        Comparator<Course> byDegreeThenCode = Comparator.comparingInt(this::degree).reversed()
                .thenComparing(Course::getCourseCode, Comparator.nullsLast(Comparator.naturalOrder()));
        List<Course> ordered = new ArrayList<>(adjacency.keySet());
        ordered.sort(byDegreeThenCode);

        List<Course> best = new ArrayList<>();
        int starts = Math.min(CLIQUE_START_COURSES, ordered.size());
        for (int i = 0; i < starts; i++) {
            Course start = ordered.get(i);
            List<Course> clique = new ArrayList<>();
            clique.add(start);

            List<Course> candidates = new ArrayList<>(adjacency.get(start).keySet());
            candidates.sort(byDegreeThenCode);
            for (Course v : candidates) {
                if (stopped.getAsBoolean()) return best;
                boolean adjacentToAll = true;
                for (Course member : clique) {
                    if (!areInConflict(v, member)) {
                        adjacentToAll = false;
                        break;
                    }
                }
                if (adjacentToAll) clique.add(v);
            }
            if (clique.size() > best.size()) best = clique;
        }
        return best;
    }
}
