package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Schedule;

import java.nio.file.Path;

/**
 * Saves and loads {@link Schedule} objects to/from the filesystem.
 * JSON serialisation is performed via Gson; only schedules marked as
 * valid are written to file.
 *
 * <p>Design Document: Sections 5.3, 6, 10 — Persistence Layer<br>
 * Owner: Fatih</p>
 */
public class ScheduleRepository {

    /**
     * Serialises {@code schedule} as JSON (via Gson) and writes it to
     * {@code targetPath}.
     *
     * @param schedule   the schedule to persist (must be valid)
     * @param targetPath destination file path
     */
    public void saveSchedule(Schedule schedule, Path targetPath) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Deserialises a JSON schedule file previously created by
     * {@link #saveSchedule}.
     *
     * @param sourcePath path to the JSON file
     * @return the reconstructed Schedule
     */
    public Schedule loadSchedule(Path sourcePath) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Exports {@code schedule} as a CSV file suitable for import into
     * spreadsheet applications.  Only valid schedules are exported.
     *
     * @param schedule the schedule to export (must be valid)
     * @param csvPath  destination CSV file path
     */
    public void exportToCsv(Schedule schedule, Path csvPath) {
        throw new UnsupportedOperationException("TODO");
    }
}
