package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Schedule {

    private final ExamPeriod examPeriod;
    private List<Exam> exams;
    // set only by ConstraintChecker (ASM 08)
    private boolean valid;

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
        return valid;
    }

    // called only by ConstraintChecker (ASM 08)
    public void setValid(boolean v) {
        this.valid = v;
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
