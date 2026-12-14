package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

public class ExamAssignment {

    private final Classroom classroom;
    private List<Student> assignedStudents;

    public ExamAssignment(Classroom classroom) {
        this.classroom = classroom;
        this.assignedStudents = new ArrayList<>();
    }

    public Classroom getClassroom() {
        return classroom;
    }

    public List<Student> getAssignedStudents() {
        return assignedStudents;
    }

    public int getAssignedCount() {
        return assignedStudents.size();
    }
}
