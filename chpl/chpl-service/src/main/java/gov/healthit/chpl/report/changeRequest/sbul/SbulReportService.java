package gov.healthit.chpl.report.changeRequest.sbul;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import gov.healthit.chpl.scheduler.job.report.changeRequest.sbul.SbulChangeRequestListingReport;
import gov.healthit.chpl.scheduler.job.report.changeRequest.sbul.SbulChangeRequestReportDAO;
import gov.healthit.chpl.scheduler.job.report.changeRequest.sbul.SbulChangeRequestSummary;
import gov.healthit.chpl.scheduler.job.report.changeRequest.sbul.SbulReportingPeriodUtil;
import lombok.extern.log4j.Log4j2;

@Log4j2
@Component
public class SbulReportService {

    private SbulChangeRequestReportDAO sbulChangeRequestReportDao;
    private SbulReportingPeriodUtil sbulReportingPeriodUtil;

    @Autowired
    public SbulReportService(SbulChangeRequestReportDAO sbulChangeRequestReportDao,
            SbulReportingPeriodUtil sbulReportingPeriodUtil) {
        this.sbulChangeRequestReportDao = sbulChangeRequestReportDao;
        this.sbulReportingPeriodUtil = sbulReportingPeriodUtil;
    }

    @Transactional
    public List<SbulChangeRequestSummary> getSbulChangeRequestReports() {
        return sbulChangeRequestReportDao.getAllReports();
    }

    @Transactional
    public List<SbulChangeRequestListingReport> getSbulChangeRequestListingReports() {
        return sbulChangeRequestReportDao.getListingStatusesForReport(sbulReportingPeriodUtil.getCurrentOrMostRecentPastReportingWindowStart(),
                sbulReportingPeriodUtil.getCurrentOrMostRecentPastReportingWindowEnd());
    }
}
