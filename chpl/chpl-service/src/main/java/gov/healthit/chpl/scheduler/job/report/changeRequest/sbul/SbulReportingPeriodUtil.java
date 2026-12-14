package gov.healthit.chpl.scheduler.job.report.changeRequest.sbul;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

public class SbulReportingPeriodUtil {

    public static LocalDate getCurrentOrMostRecentPastReportingWindowStart() {
        return LocalDateTime.now().with(TemporalAdjusters.firstDayOfYear()).toLocalDate();
    }

    public static LocalDate getCurrentOrMostRecentPastReportingWindowEnd() {
        return LocalDateTime.now().with(TemporalAdjusters.lastDayOfYear()).toLocalDate();
    }
}
