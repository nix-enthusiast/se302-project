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
    private final Gson gson = new GsonBuilder().setStrictness(com.google.gson.Strictness.STRICT).setPrettyPrinting().create();

    public void saveSchedule(Schedule schedule, Path targetPath) {
        requireValid(schedule);
        if (targetPath == null) throw new IllegalArgumentException("Target path is required.");
        SavedSchedule saved = toSavedSchedule(schedule);
        try {
            replace(targetPath, gson.toJson(saved));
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
            if (saved.restrictions != null) period.setRestrictions(saved.restrictions);
            Map<String, TimeSlot> slotsByKey = new LinkedHashMap<>();
            if (saved.periodSlots != null) {
                for (SavedSlot item : saved.periodSlots) {
                    if (item.slotIndex == null || item.available == null) {
                        throw new IllegalArgumentException("Incomplete timetable slot.");
                    }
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
                    if (item.slotIndex == null) throw new IllegalArgumentException("Missing exam slot number.");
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
            boolean zeroBased = schedule.getExamPeriod().getSlotsByDay().getOrDefault(slot.getDate(), List.of())
                    .stream().anyMatch(s -> s.getSlotIndex() == 0);
            for (ExamAssignment assignment : exam.getAssignments()) {
                csv.append(csv(slot.getDate().toString())).append(',')
                        .append(slot.getSlotIndex() + (zeroBased ? 1L : 0L)).append(',')
                        .append(csv(slot.getStartTime().toString())).append(',')
                        .append(csv(exam.getCourse().getCourseCode())).append(',')
                        .append(csv(assignment.getClassroom().getRoomId())).append(',')
                        .append(assignment.getAssignedCount()).append('\n');
            }
        }
        try {
            replace(csvPath, csv.toString());
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not export CSV to " + csvPath, ex);
        }
    }

    private static void replace(Path target, String contents) throws IOException {
        Path destination = target.toAbsolutePath();
        Path parent = destination.getParent();
        if (parent == null) throw new IOException("Choose a file inside a directory.");
        Files.createDirectories(parent);
        Path staged = Files.createTempFile(parent, ".aess-", ".tmp");
        try {
            Files.writeString(staged, contents, StandardCharsets.UTF_8);
            // Fail safely on filesystems without atomic replacement, leaving the previous output intact.
            Files.move(staged, destination, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staged);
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
        saved.restrictions = period.getRestrictions();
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
        List<ExamPeriod.Restriction> restrictions;
        String startDate; int numberOfDays; List<SavedSlot> periodSlots; List<SavedExam> exams;
    }
    private static class SavedSlot { String date; Integer slotIndex; String startTime; Boolean available; }
    private static class SavedExam {
        String courseCode; String date; Integer slotIndex; String startTime; List<SavedAssignment> assignments;
    }
    private static class SavedAssignment {
        String classroomId; int capacity; String buildingBlock; int floor; List<String> studentIds;
    }
}
