package edu.ieu.se302.examscheduler.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ScheduleRepository {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public void saveSchedule(Schedule schedule, Path targetPath) {
        requireValid(schedule);
        if (targetPath == null) throw new IllegalArgumentException("Target path is required.");
        SavedSchedule saved = toSavedSchedule(schedule);
        try {
            Path parent = targetPath.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Files.writeString(targetPath, gson.toJson(saved), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not save schedule to " + targetPath, ex);
        }
    }

    public Schedule loadSchedule(Path sourcePath) {
        if (sourcePath == null) throw new IllegalArgumentException("Source path is required.");
        try (Reader reader = Files.newBufferedReader(sourcePath, StandardCharsets.UTF_8)) {
            SavedSchedule saved = gson.fromJson(reader, SavedSchedule.class);
            if (saved == null || saved.startDate == null) throw new IllegalArgumentException("Invalid schedule JSON.");
            ExamPeriod period = new ExamPeriod(LocalDate.parse(saved.startDate), saved.numberOfDays);
            Map<String, TimeSlot> slotsByKey = new LinkedHashMap<>();
            if (saved.periodSlots != null) {
                for (SavedSlot item : saved.periodSlots) {
                    TimeSlot slot = new TimeSlot(LocalDate.parse(item.date), item.slotIndex, LocalTime.parse(item.startTime));
                    slot.setAvailable(item.available);
                    period.addSlotToDay(slot.getDate(), slot);
                    if (slotsByKey.putIfAbsent(slotKey(item.date, item.slotIndex), slot) != null) {
                        throw new IllegalArgumentException("Duplicate timetable slot.");
                    }
                    if (!item.available) period.markUnavailable(slot);
                }
            }
            Schedule schedule = new Schedule(period);
            Map<String, Course> courses = new LinkedHashMap<>();
            Map<String, Student> students = new LinkedHashMap<>();
            if (saved.exams != null) {
                for (SavedExam item : saved.exams) {
                    Course course = courses.computeIfAbsent(item.courseCode, Course::new);
                    // Only older files without a period slot list may infer slots from exams.
                    if (saved.periodSlots != null && !slotsByKey.containsKey(slotKey(item.date, item.slotIndex))) {
                        throw new IllegalArgumentException("Exam refers to an unconfigured slot.");
                    }
                    TimeSlot slot = slotsByKey.computeIfAbsent(slotKey(item.date, item.slotIndex),
                            key -> {
                                TimeSlot created = new TimeSlot(LocalDate.parse(item.date), item.slotIndex,
                                        LocalTime.parse(item.startTime));
                                period.addSlotToDay(created.getDate(), created);
                                return created;
                            });
                    if (!slot.getStartTime().equals(LocalTime.parse(item.startTime))) {
                        throw new IllegalArgumentException("Exam time differs from the configured slot.");
                    }
                    Exam exam = new Exam(course, slot);
                    if (item.assignments != null) {
                        for (SavedAssignment assignmentData : item.assignments) {
                            Classroom room = new Classroom(assignmentData.classroomId, assignmentData.capacity);
                            room.setBuildingBlock(assignmentData.buildingBlock);
                            room.setFloor(assignmentData.floor);
                            ExamAssignment assignment = new ExamAssignment(room);
                            if (assignmentData.studentIds != null) {
                                for (String id : assignmentData.studentIds) {
                                    Student student = students.computeIfAbsent(id, Student::new);
                                    assignment.getAssignedStudents().add(student);
                                    student.addCourse(course);
                                }
                            }
                            exam.addAssignment(assignment);
                        }
                    }
                    schedule.getExams().add(exam);
                }
            }
            return schedule;
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not load schedule from " + sourcePath, ex);
        }
    }

    public void exportToCsv(Schedule schedule, Path csvPath) {
        requireValid(schedule);
        if (csvPath == null) throw new IllegalArgumentException("CSV path is required.");
        StringBuilder csv = new StringBuilder("Date,Slot,StartTime,CourseCode,ClassroomID,AssignedStudentCount\n");
        for (Exam exam : schedule.getExams()) {
            TimeSlot slot = exam.getTimeSlot();
            for (ExamAssignment assignment : exam.getAssignments()) {
                csv.append(csv(slot.getDate().toString())).append(',')
                        .append(slot.getSlotIndex() + 1).append(',')
                        .append(csv(slot.getStartTime().toString())).append(',')
                        .append(csv(exam.getCourse().getCourseCode())).append(',')
                        .append(csv(assignment.getClassroom().getRoomId())).append(',')
                        .append(assignment.getAssignedCount()).append('\n');
            }
        }
        try {
            Path parent = csvPath.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Files.writeString(csvPath, csv.toString(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not export CSV to " + csvPath, ex);
        }
    }

    private void requireValid(Schedule schedule) {
        if (schedule == null || !schedule.isValid())
            throw new IllegalStateException("Only a schedule validated by ConstraintChecker can be saved or exported.");
    }

    private SavedSchedule toSavedSchedule(Schedule schedule) {
        SavedSchedule saved = new SavedSchedule();
        ExamPeriod period = schedule.getExamPeriod();
        saved.startDate = period.getStartDate().toString();
        saved.numberOfDays = period.getNumberOfDays();
        saved.periodSlots = new ArrayList<>();
        for (Map.Entry<LocalDate, List<TimeSlot>> day : period.getSlotsByDay().entrySet()) {
            for (TimeSlot slot : day.getValue()) {
                SavedSlot item = new SavedSlot();
                item.date = slot.getDate().toString(); item.slotIndex = slot.getSlotIndex();
                item.startTime = slot.getStartTime().toString(); item.available = slot.isAvailable();
                saved.periodSlots.add(item);
            }
        }
        saved.exams = new ArrayList<>();
        for (Exam exam : schedule.getExams()) {
            SavedExam item = new SavedExam();
            item.courseCode = exam.getCourse().getCourseCode();
            item.date = exam.getTimeSlot().getDate().toString();
            item.slotIndex = exam.getTimeSlot().getSlotIndex();
            item.startTime = exam.getTimeSlot().getStartTime().toString();
            item.assignments = new ArrayList<>();
            for (ExamAssignment assignment : exam.getAssignments()) {
                SavedAssignment a = new SavedAssignment();
                Classroom room = assignment.getClassroom();
                a.classroomId = room.getRoomId(); a.capacity = room.getCapacity();
                a.buildingBlock = room.getBuildingBlock(); a.floor = room.getFloor();
                a.studentIds = assignment.getAssignedStudents().stream().map(Student::getStudentId).toList();
                item.assignments.add(a);
            }
            saved.exams.add(item);
        }
        return saved;
    }

    private String csv(String value) {
        if (value == null) return "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static String slotKey(String date, int index) { return date + "#" + index; }

    private static class SavedSchedule {
        String startDate; int numberOfDays; List<SavedSlot> periodSlots; List<SavedExam> exams;
    }
    private static class SavedSlot { String date; int slotIndex; String startTime; boolean available; }
    private static class SavedExam {
        String courseCode; String date; int slotIndex; String startTime; List<SavedAssignment> assignments;
    }
    private static class SavedAssignment {
        String classroomId; int capacity; String buildingBlock; int floor; List<String> studentIds;
    }
}
