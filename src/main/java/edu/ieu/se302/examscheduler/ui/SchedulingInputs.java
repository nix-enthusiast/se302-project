package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.service.ConstraintChecker;
import edu.ieu.se302.examscheduler.service.ImportedData;
import edu.ieu.se302.examscheduler.service.SchedulingOptions;
import edu.ieu.se302.examscheduler.service.ValidationReport;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Consumer;

import static edu.ieu.se302.examscheduler.ui.MainController.text;

/** Accepted inputs are replaced as a unit. Give mutable service calls their own copies. */
record SchedulingInputs(ImportedData data, ExamPeriod period, SchedulingOptions options) {
    SchedulingInputs copy() {
        SchedulingOptions settings = new SchedulingOptions();
        settings.setMaxSearchNodes(options.getMaxSearchNodes());
        settings.setMaxSearchTime(options.getMaxSearchTime());
        settings.setSameBlockAndFloor(options.isSameBlockAndFloor());
        settings.setGoal(options.getGoal());

        Map<String, Student> students = new LinkedHashMap<>();
        for (Student student : data.students()) {
            students.put(student.getStudentId(), new Student(student.getStudentId()));
        }
        List<Course> courses = new ArrayList<>();
        for (Course original : data.courses()) {
            Course course = new Course(original.getCourseCode());
            course.setPriority(original.getPriority());
            for (Student student : original.getEnrolledStudents()) {
                course.addStudent(students.get(student.getStudentId()));
            }
            courses.add(course);
        }
        List<Classroom> rooms = new ArrayList<>();
        for (Classroom original : data.classrooms()) {
            Classroom room = new Classroom(original.getRoomId(), original.getCapacity());
            room.setBuildingBlock(original.getBuildingBlock());
            room.setFloor(original.getFloor());
            rooms.add(room);
        }
        ImportedData snapshot = new ImportedData(rooms, courses, new ArrayList<>(students.values()),
                Set.copyOf(data.validStudentIds()), Set.copyOf(data.validCourseCodes()),
                data.classroomFile(), data.enrollmentFile(), data.studentListFile(), data.courseListFile());
        return new SchedulingInputs(snapshot, period == null ? null : new ExamPeriod(period), settings);
    }

    /** A saved file lists slots, so dates with no slots need to be restored explicitly.
     * Check structure before allowing even a read-only rendering of untrusted input. */
    static void prepareLoaded(Schedule loaded) {
        ExamPeriod saved = loaded.getExamPeriod();
        LocalDate first = saved.getStartDate();
        int count = saved.getNumberOfDays();
        if (count < 1 || count > 10_000 || first.toEpochDay() + count - 1 > LocalDate.MAX.toEpochDay()) {
            throw new IllegalArgumentException(text("large.range"));
        }
        for (int i = 0; i < count; i++) {
            List<TimeSlot> day = saved.getSlotsByDay().computeIfAbsent(first.plusDays(i), d -> new ArrayList<>());
            int end = 0;
            for (int k = 0; k < day.size(); k++) {
                TimeSlot slot = day.get(k);
                LocalTime start = slot.getStartTime();
                int minute = start.toSecondOfDay() / 60;
                if (slot.getSlotIndex() != k + 1 || start.getSecond() != 0 || start.getNano() != 0
                        || minute < end || minute + slot.getDurationMinutes() > 1440) {
                    throw new IllegalArgumentException(text("load.slot"));
                }
                end = minute + slot.getDurationMinutes();
            }
        }
        if (saved.getSlotsByDay().size() != count) throw new IllegalArgumentException(text("load.slot"));
        for (Exam exam : loaded.getExams()) {
            requireId(exam.getCourse().getCourseCode());
            for (ExamAssignment assignment : exam.getAssignments()) {
                requireId(assignment.getClassroom().getRoomId());
                for (Student student : assignment.getAssignedStudents()) requireId(student.getStudentId());
            }
        }
    }

    private static void requireId(String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException(text("load.id"));
    }

    boolean usable() {
        if (data == null || data.classrooms().isEmpty() || data.courses().isEmpty()
                || period == null || period.getStartDate() == null || period.getNumberOfDays() < 1) {
            return false;
        }
        for (int i = 0; i < period.getNumberOfDays(); i++) {
            if (!period.getSlotsByDay().containsKey(period.getStartDate().plusDays(i))) return false;
        }
        return !period.getAllAvailableSlots().isEmpty();
    }

    private record Slot(LocalDate date, int index, LocalTime start, int minutes, boolean available) {
        Slot(TimeSlot slot) {
            this(slot.getDate(), slot.getSlotIndex(), slot.getStartTime(),
                    slot.getDurationMinutes(), slot.isAvailable());
        }
    }

    static boolean samePeriod(ExamPeriod a, ExamPeriod b) {
        if (a == null || b == null || !a.getStartDate().equals(b.getStartDate())
                || a.getNumberOfDays() != b.getNumberOfDays()
                || !a.getSlotsByDay().keySet().equals(b.getSlotsByDay().keySet())) return false;
        for (var day : a.getSlotsByDay().entrySet()) {
            List<TimeSlot> expected = day.getValue();
            List<TimeSlot> actual = b.getSlotsByDay().get(day.getKey());
            if (expected.size() != actual.size()) return false;
            for (int i = 0; i < expected.size(); i++) {
                if (!new Slot(expected.get(i)).equals(new Slot(actual.get(i)))) return false;
            }
        }
        return a.getUnavailableSlots().stream().map(Slot::new).toList()
                .equals(b.getUnavailableSlots().stream().map(Slot::new).toList());
    }

    /** Check provenance before asking the checker to decide all scheduling constraints. */
    private boolean matches(Schedule schedule) {
        if (schedule == null || !samePeriod(period, schedule.getExamPeriod())) return false;
        Set<Slot> allowed = new HashSet<>();
        period.getAllAvailableSlots().forEach(slot -> allowed.add(new Slot(slot)));
        period.getUnavailableSlots().forEach(slot -> allowed.remove(new Slot(slot)));

        Map<String, Set<Student>> enrollments = new HashMap<>();
        for (Course course : data.courses()) {
            enrollments.put(course.getCourseCode(), new HashSet<>(course.getEnrolledStudents()));
        }
        Map<String, Classroom> rooms = new HashMap<>();
        data.classrooms().forEach(room -> rooms.put(room.getRoomId(), room));
        for (Exam exam : schedule.getExams()) {
            if (exam.getTimeSlot() == null || !allowed.contains(new Slot(exam.getTimeSlot()))) return false;
            Course course = exam.getCourse();
            Set<Student> enrolled = enrollments.get(course.getCourseCode());
            if (enrolled == null || enrolled.size() != course.getEnrollmentCount()
                    || !enrolled.equals(new HashSet<>(course.getEnrolledStudents()))) return false;
            for (ExamAssignment assignment : exam.getAssignments()) {
                Classroom room = assignment.getClassroom();
                Classroom known = rooms.get(room.getRoomId());
                if (known == null || known.getCapacity() != room.getCapacity()
                        || known.getFloor() != room.getFloor()
                        || !Objects.equals(known.getBuildingBlock(), room.getBuildingBlock())
                        || !enrolled.containsAll(assignment.getAssignedStudents())) return false;
            }
        }
        return true;
    }

    void validate(Schedule schedule, ConstraintChecker checker) {
        if (!matches(schedule)) throw new IllegalStateException(text("mismatch"));
        // Check the configured order separately only if the shared slot model
        // treats adjacent positions separated by a clock gap as independent.
        if (period.getSlotsByDay().values().stream().anyMatch(SchedulingInputs::hasGap)) {
            Schedule ordered = remapSlots(schedule, slot -> slot.setStartTime(
                    LocalTime.MIDNIGHT.plusMinutes((slot.getSlotIndex() - 1L) * TimeSlot.DURATION_MINUTES)));
            ValidationReport report = checker.check(ordered, data, options);
            if (!report.isValid()) throw invalid(report);
        }
        requireValid(schedule, checker);
    }

    private static boolean hasGap(List<TimeSlot> day) {
        for (int i = 1; i < day.size(); i++) {
            if (!day.get(i).isConsecutiveTo(day.get(i - 1))) return true;
        }
        return false;
    }

    private void requireValid(Schedule schedule, ConstraintChecker checker) {
        if (!checker.validate(schedule, data, options) || !schedule.isValid()) {
            throw invalid(checker.check(schedule, data, options));
        }
    }

    private IllegalStateException invalid(ValidationReport report) {
        String detail = report.getViolations().isEmpty() ? "" : report.getViolations().getFirst().getMessage();
        return new IllegalStateException(text("invalid.schedule", detail));
    }

    /** The CSV writer adds one to each slot. Stage 1 and the scheduler use one-based slots. */
    Schedule forCsv(Schedule schedule, ConstraintChecker checker) {
        Schedule copy = remapSlots(schedule, slot -> slot.setSlotIndex(slot.getSlotIndex() - 1));
        requireValid(copy, checker);
        return copy;
    }

    private static Schedule remapSlots(Schedule original, Consumer<TimeSlot> transform) {
        ExamPeriod copy = new ExamPeriod(original.getExamPeriod());
        Map<Slot, TimeSlot> byOriginal = new HashMap<>();
        for (List<TimeSlot> day : copy.getSlotsByDay().values()) {
            for (TimeSlot slot : day) {
                byOriginal.put(new Slot(slot), slot);
                transform.accept(slot);
            }
        }
        Schedule result = new Schedule(copy);
        for (Exam exam : original.getExams()) {
            Exam mapped = new Exam(exam.getCourse(), byOriginal.get(new Slot(exam.getTimeSlot())));
            mapped.getAssignments().addAll(exam.getAssignments());
            result.getExams().add(mapped);
        }
        return result;
    }
}
