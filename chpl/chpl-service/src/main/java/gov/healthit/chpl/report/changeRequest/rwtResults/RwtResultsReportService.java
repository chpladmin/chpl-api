package gov.healthit.chpl.report.changeRequest.rwtResults;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import gov.healthit.chpl.realworldtesting.manager.RealWorldTestingReportService;
import gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults.RwtResultsChangeRequestListingReport;
import gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults.RwtResultsChangeRequestReportDAO;
import gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults.RwtResultsChangeRequestSummary;
import lombok.extern.log4j.Log4j2;

@Log4j2
@Component
public class RwtResultsReportService {

    private RwtResultsChangeRequestReportDAO rwtResultsChangeRequestReportDao;
    private RealWorldTestingReportService rwtReportService;

    @Autowired
    public RwtResultsReportService(RwtResultsChangeRequestReportDAO rwtResultsChangeRequestReportDao,
            RealWorldTestingReportService rwtReportService) {
        this.rwtResultsChangeRequestReportDao = rwtResultsChangeRequestReportDao;
        this.rwtReportService = rwtReportService;
    }

    @Transactional
    public List<RwtResultsChangeRequestSummary> getRwtResultsChangeRequestReports() {
        return rwtResultsChangeRequestReportDao.getAllReports();
    }

    @Transactional
    public List<RwtResultsChangeRequestListingReport> getRwtResultsChangeRequestListingReports() {
        return rwtResultsChangeRequestReportDao.getListingStatusesForReport(
                rwtReportService.getCurrentOrMostRecentPastResultsStartDate(),
                rwtReportService.getCurrentOrMostRecentResultsDataGatheringStopDate());
    }
}
