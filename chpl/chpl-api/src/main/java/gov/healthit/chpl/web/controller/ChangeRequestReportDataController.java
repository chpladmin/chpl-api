package gov.healthit.chpl.web.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import gov.healthit.chpl.report.ReportDataManager;
import gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults.RwtResultsChangeRequestListingReport;
import gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults.RwtResultsChangeRequestSummary;
import gov.healthit.chpl.scheduler.job.report.changeRequest.sbul.SbulChangeRequestListingReport;
import gov.healthit.chpl.scheduler.job.report.changeRequest.sbul.SbulChangeRequestSummary;
import gov.healthit.chpl.util.LogMethodUsage;
import gov.healthit.chpl.util.SwaggerSecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "report-data/change-requests", description = "Provides reporting data for change requests")
@RestController
@RequestMapping("/report-data/change-requests")
public class ChangeRequestReportDataController {

    private ReportDataManager reportDataManager;

    @Autowired
    public ChangeRequestReportDataController(ReportDataManager reportDataManager) {
        this.reportDataManager = reportDataManager;
    }

    @Operation(summary = "Retrieves the data used to generate the change requests report for RWT Results.",
            description = "Retrieves the data used to generate the change requests report for RWT Results.",
            security = {
                    @SecurityRequirement(name = SwaggerSecurityRequirement.API_KEY)
    })
    @LogMethodUsage
    @RequestMapping(value = "/rwt-results", method = RequestMethod.GET, produces = "application/json; charset=utf-8")
    public @ResponseBody List<RwtResultsChangeRequestSummary> getRwtResultsChangeRequestReports() {
        return reportDataManager.getRwtResultsReportService().getRwtResultsChangeRequestReports();
    }

    @Operation(summary = "Retrieves the data used to generate the change requests report for RWT Results.",
            description = "Retrieves the data used to generate the change requests report for RWT Results. "
                    + "The reportId parameter is the \"id\" from any report returned from the /report-data/change-requests/rwt-results endpoint.",
            security = {
                    @SecurityRequirement(name = SwaggerSecurityRequirement.API_KEY)
    })
    @LogMethodUsage
    @RequestMapping(value = "/rwt-results/listings/{reportId}", method = RequestMethod.GET, produces = "application/json; charset=utf-8")
    public @ResponseBody List<RwtResultsChangeRequestListingReport> getRwtChangeRequestListingReports(
            @PathVariable("reportId") Long reportId) {
        return reportDataManager.getRwtResultsReportService().getRwtResultsChangeRequestListingReports(reportId);
    }

    @Operation(summary = "Retrieves the data used to generate the change requests report for SBUL updates.",
            description = "Retrieves the data used to generate the change requests report for SBUL updates.",
            security = {
                    @SecurityRequirement(name = SwaggerSecurityRequirement.API_KEY)
    })
    @LogMethodUsage
    @RequestMapping(value = "/sbul", method = RequestMethod.GET, produces = "application/json; charset=utf-8")
    public @ResponseBody List<SbulChangeRequestSummary> getSbulChangeRequestReports() {
        return reportDataManager.getSbulReportService().getSbulChangeRequestReports();
    }

    @Operation(summary = "Retrieves the data used to generate the change requests report for SBUL updates.",
            description = "Retrieves the data used to generate the change requests report for SBUL updates. "
                    + "The reportId parameter is the \"id\" from any report returned from the /report-data/change-requests/sbul endpoint.",
            security = {
                    @SecurityRequirement(name = SwaggerSecurityRequirement.API_KEY)
    })
    @LogMethodUsage
    @RequestMapping(value = "/sbul/listings/{reportId}", method = RequestMethod.GET, produces = "application/json; charset=utf-8")
    public @ResponseBody List<SbulChangeRequestListingReport> getSbulChangeRequestListingReports(
            @PathVariable("reportId") Long reportId) {
        return reportDataManager.getSbulReportService().getSbulChangeRequestListingReports(reportId);
    }
}
