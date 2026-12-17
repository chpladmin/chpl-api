package gov.healthit.chpl.scheduler.job.report.changeRequest.sbul;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SbulReportingPeriodUtil {

    private String sbulReportingStartMmDd;
    private String sbulReportingEndMmDd;
    private DateTimeFormatter formatter;

    @Autowired
    public SbulReportingPeriodUtil(@Value("${sbulReportingStartDayOfYear}") String sbulReportingStartMmDd,
            @Value("${sbulReportingEndDayOfYear}") String sbulReportingEndMmDd) {
        formatter = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        this.sbulReportingStartMmDd = sbulReportingStartMmDd;
        this.sbulReportingEndMmDd = sbulReportingEndMmDd;
    }

    public LocalDate getCurrentOrMostRecentPastReportingWindowStart() {
        String mmddyyyy = sbulReportingStartMmDd + "/" + LocalDate.now().getYear() + "";
        return LocalDate.parse(mmddyyyy, formatter);
    }

    public LocalDate getCurrentOrMostRecentPastReportingWindowEnd() {
        String mmddyyyy = sbulReportingEndMmDd + "/" + LocalDate.now().getYear() + "";
        return LocalDate.parse(mmddyyyy, formatter);
    }
}
