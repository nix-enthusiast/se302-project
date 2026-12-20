package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Schedule {

    private final ExamPeriod examPeriod;
    private List<Exam> exams;
    // set only by ConstraintChecker (ASM 08)
    private List<Object> validatedState;

    public Schedule(ExamPeriod examPeriod) {
        this.examPeriod = examPeriod;
        this.exams = new ArrayList<>();
    }
    public ExamPeriod getExamPeriod() {
        return examPeriod;
    }

    public List<Exam> getExams() {
        return exams;
    }

    public boolean isValid() {
        if (validatedState != null && !validatedState.equals(state())) validatedState = null;
        return validatedState != null;
    }

    // called only by ConstraintChecker (ASM 08)
    public void setValid(boolean v) {
        validatedState = v ? state() : null;
    }

    // All public model lists remain editable. Compare values, including nested edits, without hash collisions.
    private List<Object> state() {
        List<Object> values = new ArrayList<>();
        if (examPeriod != null) {
            values.add(examPeriod.getStartDate());
            values.add(examPeriod.getNumberOfDays());
            values.add(examPeriod.getRestrictions());
            examPeriod.getSlotsByDay().forEach((date, slots) -> {
                values.add(date);
                if (slots == null) values.add(null);
                else slots.forEach(slot -> addSlot(values, slot));
            });
            values.add(examPeriod.getUnavailableSlots().size());
            examPeriod.getUnavailableSlots().forEach(slot -> addSlot(values, slot));
        }
        values.add(exams.size());
        for (Exam exam : exams) {
            if (exam == null || exam.getCourse() == null) return List.of();
            values.add(exam.getCourse().getCourseCode());
            values.add(new ArrayList<>(exam.getCourse().getEnrolledStudents()));
            addSlot(values, exam.getTimeSlot());
            values.add(exam.getAssignments().size());
            for (ExamAssignment assignment : exam.getAssignments()) {
                if (assignment == null || assignment.getClassroom() == null) return List.of();
                Classroom room = assignment.getClassroom();
                values.add(room.getRoomId());
                values.add(room.getCapacity());
                values.add(room.getBuildingBlock());
                values.add(room.getFloor());
                values.add(new ArrayList<>(assignment.getAssignedStudents()));
            }
        }
        return values;
    }

    private static void addSlot(List<Object> values, TimeSlot slot) {
        if (slot == null) {
            values.add(null);
            return;
        }
        values.add(slot.getDate());
        values.add(slot.getSlotIndex());
        values.add(slot.getStartTime());
        values.add(slot.isAvailable());
    }

    public List<Exam> getExamsByClassroom(String roomId) {
        List<Exam> result = new ArrayList<>();
        for (Exam exam : exams) {
            if (exam.getAssignments().stream().anyMatch(a -> a.getClassroom() != null
                    && java.util.Objects.equals(roomId, a.getClassroom().getRoomId()))) result.add(exam);
        }
        return result;
    }

    public List<Exam> getExamsByStudent(String studentId) {
        List<Exam> result = new ArrayList<>();
        for (Exam exam : exams) {
            boolean found = exam.getAssignments().stream().flatMap(a -> a.getAssignedStudents().stream())
                    .anyMatch(st -> st != null && java.util.Objects.equals(studentId, st.getStudentId()));
            if (found) result.add(exam);
        }
        return result;
    }

    public Exam getExamsByCourse(String courseCode) {
        for (Exam exam : exams) {
            if (exam.getCourse() != null && java.util.Objects.equals(courseCode, exam.getCourse().getCourseCode())) return exam;
        }
        return null;
    }

    public List<Exam> getExamsBySlot(LocalDate d, int idx) {
        List<Exam> result = new ArrayList<>();
        for (Exam exam : exams) {
            TimeSlot slot = exam.getTimeSlot();
            if (slot != null && java.util.Objects.equals(d, slot.getDate()) && slot.getSlotIndex() == idx) result.add(exam);
        }
        return result;
    }
}
