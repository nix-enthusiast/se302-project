package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.service.ConstraintChecker;
import edu.ieu.se302.examscheduler.service.ImportedData;
import edu.ieu.se302.examscheduler.service.SchedulingOptions;

import java.nio.file.Files;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;


import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleRepositoryTest {

    @TempDir
    Path tempDir;

    private final ScheduleRepository repository = new ScheduleRepository();

    @Test
    void saveScheduleShouldRejectInvalidSchedule() {
        Schedule schedule = new Schedule(
                new ExamPeriod(LocalDate.of(2026, 12, 20), 2)
        );

        Path file = tempDir.resolve("schedule.json");

        assertThrows(
                IllegalStateException.class,
                () -> repository.saveSchedule(schedule, file)
        );
    }

    @Test
    void exportToCsvShouldRejectInvalidSchedule() {
        Schedule schedule = new Schedule(
                new ExamPeriod(LocalDate.of(2026, 12, 20), 2)
        );

        Path file = tempDir.resolve("schedule.csv");

        assertThrows(
                IllegalStateException.class,
                () -> repository.exportToCsv(schedule, file)
        );
    }

    @Test
    void loadScheduleShouldRestoreScheduleFromJson() throws Exception {
        Path file = tempDir.resolve("schedule.json");

        String json = """
            {
              "startDate": "2026-12-20",
              "numberOfDays": 2,
              "periodSlots": [
                {
                  "date": "2026-12-20",
                  "slotIndex": 0,
                  "startTime": "09:00",
                  "available": true
                }
              ],
              "exams": [
                {
                  "courseCode": "CS101",
                  "date": "2026-12-20",
                  "slotIndex": 0,
                  "startTime": "09:00",
                  "assignments": []
                }
              ]
            }
            """;

        java.nio.file.Files.writeString(file, json);

        Schedule loaded = repository.loadSchedule(file);

        assertNotNull(loaded);
        assertEquals("2026-12-20",
                loaded.getExamPeriod().getStartDate().toString());
        assertEquals(2, loaded.getExamPeriod().getNumberOfDays());
        assertEquals(1, loaded.getExams().size());
        assertEquals("CS101",
                loaded.getExams().get(0).getCourse().getCourseCode());
    }

    @Test
    void loadScheduleShouldNotAutomaticallyMarkScheduleAsValid() throws Exception {
        Path file = tempDir.resolve("schedule.json");

        String json = """
            {
              "startDate": "2026-12-20",
              "numberOfDays": 2,
              "periodSlots": [],
              "exams": []
            }
            """;

        java.nio.file.Files.writeString(file, json);

        Schedule loaded = repository.loadSchedule(file);

        assertFalse(loaded.isValid());
    }


    @Test
    void exportToCsvShouldCreateCsvForValidSchedule() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 20);

        Student student = new Student("S001");
        Course course = new Course("CS101");
        course.addStudent(student);

        Classroom classroom = new Classroom("A101", 30);

        ExamPeriod period = new ExamPeriod(date, 2);
        TimeSlot slot = new TimeSlot(date, 0, LocalTime.of(9, 0));
        period.addSlotToDay(date, slot);

        Schedule schedule = new Schedule(period);

        Exam exam = new Exam(course, slot);
        ExamAssignment assignment = new ExamAssignment(classroom);
        assignment.getAssignedStudents().add(student);
        exam.addAssignment(assignment);
        schedule.getExams().add(exam);

        ImportedData data = new ImportedData(
                List.of(classroom),
                List.of(course),
                List.of(student),
                Set.of("S001"),
                Set.of("CS101"),
                null, null, null, null
        );

        ConstraintChecker checker = new ConstraintChecker();

        assertTrue(checker.validate(schedule, data, new SchedulingOptions()));

        Path csvFile = tempDir.resolve("schedule.csv");

        repository.exportToCsv(schedule, csvFile);

        assertTrue(Files.exists(csvFile));

        String content = Files.readString(csvFile);

        assertTrue(content.contains("Date,Slot,StartTime,CourseCode,ClassroomID,AssignedStudentCount"));
        assertTrue(content.contains("\"CS101\""));
        assertTrue(content.contains("\"A101\""));
        assertTrue(content.contains(",1\n"));
    }


}
