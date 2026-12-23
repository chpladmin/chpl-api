package gov.healthit.chpl.report;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PostFilter;
import org.springframework.stereotype.Component;

import gov.healthit.chpl.developer.search.DeveloperSearchResult;
import gov.healthit.chpl.domain.compliance.DirectReview;
import gov.healthit.chpl.report.changeRequest.attestation.AttestationReportService;
import gov.healthit.chpl.report.changeRequest.rwtResults.RwtResultsReportService;
import gov.healthit.chpl.report.changeRequest.sbul.SbulReportService;
import gov.healthit.chpl.exception.ValidationException;
import gov.healthit.chpl.report.attestation.AttestationReportService;
import gov.healthit.chpl.report.criteriaattribute.CriteriaAttributeReportService;
import gov.healthit.chpl.report.criteriamigrationreport.CriteriaMigrationReportDenormalized;
import gov.healthit.chpl.report.criteriamigrationreport.CriteriaMigrationReportService;
import gov.healthit.chpl.report.criteriauptodate.CriteriaUpToDateReportService;
import gov.healthit.chpl.report.developer.DeveloperReportsService;
import gov.healthit.chpl.report.developer.UniqueDeveloperCount;
import gov.healthit.chpl.report.directreview.DirectReviewCounts;
import gov.healthit.chpl.report.directreview.DirectReviewReportsService;
import gov.healthit.chpl.report.importantdates.ImportantDateReportService;
import gov.healthit.chpl.report.listing.ListingReportsService;
import gov.healthit.chpl.report.listing.UniqueListingCount;
import gov.healthit.chpl.report.listingattribute.ListingAttributeReportService;
import gov.healthit.chpl.report.nonconformity.NonconformityReportService;
import gov.healthit.chpl.report.product.ProductByAcb;
import gov.healthit.chpl.report.product.ProductReportsService;
import gov.healthit.chpl.report.product.UniqueProductCount;
import gov.healthit.chpl.report.questionableActivity.QuestionableActivityReportService;
import gov.healthit.chpl.report.questionableurl.QuestionableUrlReportService;
import gov.healthit.chpl.report.realworldtesting.RealWorldTestingReportDataService;
import gov.healthit.chpl.report.servicebaseurllistreport.ServiceBaseUrlListReportService;
import gov.healthit.chpl.report.servicebaseurllistreport.UrlUptimeMonitorEx;
import gov.healthit.chpl.report.servicebaseurllistreport.UrlUptimeMonitorSummary;
import gov.healthit.chpl.report.surveillance.CapCounts;
import gov.healthit.chpl.report.surveillance.NonconformityCounts;
import gov.healthit.chpl.report.surveillance.SurveillanceActivityCounts;
import gov.healthit.chpl.report.surveillance.SurveillanceByCriteria;
import gov.healthit.chpl.report.surveillance.SurveillanceByDeveloper;
import gov.healthit.chpl.report.surveillance.SurveillanceByRequirementType;
import gov.healthit.chpl.report.surveillance.SurveillanceReportsService;
import gov.healthit.chpl.report.svap.SvapReportService;
import gov.healthit.chpl.scheduler.job.summarystatistics.data.CertificationBodyStatistic;
import gov.healthit.chpl.search.domain.ListingSearchResult;
import lombok.Synchronized;
import lombok.extern.log4j.Log4j2;

@Log4j2
@Component
public class ReportDataManager {
    private final Object lock = new Object();

    private CriteriaMigrationReportService criteriaMigrationReportService;
    private SurveillanceReportsService surveillanceReportsService;
    private DeveloperReportsService developerReportsService;
    private ProductReportsService productReportsService;
    private ListingReportsService listingReportsService;
    private DirectReviewReportsService directReviewReportsService;
    private AttestationReportService attestationReportService;
    private RwtResultsReportService rwtResultsReportService;
    private SbulReportService sbulReportService;
    private ReportMetadataDAO reportMetadataDao;
    private CriteriaAttributeReportService criteriaAttributeReportService;
    private CriteriaUpToDateReportService criteriaUpToDateReportService;
    private ListingAttributeReportService listingAttributeReportService;
    private QuestionableUrlReportService questionableUrlReportService;
    private QuestionableActivityReportService questionableActivityReportService;
    private ServiceBaseUrlListReportService serviceBaseUrlListReportService;
    private SvapReportService svapReportService;
    private RealWorldTestingReportDataService realWorldTestingReportDataService;
    private NonconformityReportService nonconformityReportService;
    private ImportantDateReportService importantDateReportService;

    @Autowired
    public ReportDataManager(CriteriaMigrationReportService criteriaMigrationReportService,
            DeveloperReportsService developerReportsService,
            SurveillanceReportsService surveillanceReportsService,
            ProductReportsService productReportsService,
            ListingReportsService listingReportsService,
            DirectReviewReportsService directReviewReportsService,
            AttestationReportService attestationReportService,
            RwtResultsReportService rwtResultsReportService,
            SbulReportService sbulReportService,
            ReportMetadataDAO reportMetadataDao,
            CriteriaAttributeReportService criteriaAttributeReportService,
            CriteriaUpToDateReportService criteriaUpToDateReportService,
            ListingAttributeReportService listingAttributeReportService,
            QuestionableUrlReportService questionableUrlReportService,
            QuestionableActivityReportService questionableActivityReportService,
            ServiceBaseUrlListReportService serviceBaseUrlListReportService,
            SvapReportService svapReportService,
            RealWorldTestingReportDataService realWorldTestingReportDataService,
            NonconformityReportService nonconformityReportService,
            ImportantDateReportService importantDateReportService) {

        this.criteriaMigrationReportService = criteriaMigrationReportService;
        this.developerReportsService = developerReportsService;
        this.surveillanceReportsService = surveillanceReportsService;
        this.productReportsService = productReportsService;
        this.listingReportsService = listingReportsService;
        this.serviceBaseUrlListReportService = serviceBaseUrlListReportService;
        this.directReviewReportsService = directReviewReportsService;
        this.attestationReportService = attestationReportService;
        this.rwtResultsReportService = rwtResultsReportService;
        this.sbulReportService = sbulReportService;
        this.reportMetadataDao = reportMetadataDao;
        this.criteriaAttributeReportService = criteriaAttributeReportService;
        this.criteriaUpToDateReportService = criteriaUpToDateReportService;
        this.listingAttributeReportService = listingAttributeReportService;
        this.questionableUrlReportService = questionableUrlReportService;
        this.questionableActivityReportService = questionableActivityReportService;
        this.serviceBaseUrlListReportService = serviceBaseUrlListReportService;
        this.svapReportService = svapReportService;
        this.realWorldTestingReportDataService = realWorldTestingReportDataService;
        this.nonconformityReportService = nonconformityReportService;
        this.importantDateReportService = importantDateReportService;
    }

    @PostFilter("@permissions.hasAccess(T(gov.healthit.chpl.permissions.Permissions).REPORTS, "
            + "T(gov.healthit.chpl.permissions.domains.ReportDomainPermissions).GET_REPORT_METADATA, filterObject)")
    public List<ReportMetadata> getReportMetadata(String reportGroup) {
        return reportMetadataDao.getReportMetadata(reportGroup);
    }

    @Synchronized("lock")
    public List<CriteriaMigrationReportDenormalized> getHti1CriteriaMigrationReport() {
        return criteriaMigrationReportService.getHtiReportData(CriteriaMigrationReportService.HTI1_REPORT_ID);
    }

    @Synchronized("lock")
    public List<SurveillanceByDeveloper> getSurveillanceOpenDuringTheLastYearForActiveDevelopers() {
        return surveillanceReportsService.getSurveillanceOpenDuringTheLastYearForActiveDevelopers();
    }

    @Synchronized("lock")
    public List<SurveillanceByCriteria> getSurveillanceByCriteriaOpenDuringTheLastYearForActiveListings() {
        return surveillanceReportsService.getSurveillanceByCriteriaOpenDuringTheLastYearForActiveListings();
    }

    @Synchronized("lock")
    public List<SurveillanceByRequirementType> getSurveillanceByRequirementTypeOpenDuringTheLastYearForActiveListings() {
        return surveillanceReportsService.getSurveillanceByRequirementTypeOpenDuringTheLastYearForActiveListings();
    }

    @Synchronized("lock")
    public SurveillanceActivityCounts getSurveillanceActivityCounts() {
        return surveillanceReportsService.getSurveiilanceActivityCounts();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getOpenSurveillanceActivityCountsByAcb() {
        return surveillanceReportsService.getOpenSurveillanceActivityCountsByAcb();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getListingsWithOpenSurveillance() {
        return surveillanceReportsService.getListingsWithOpenSurveillance();
    }

    @Synchronized("lock")
    public NonconformityCounts getNonconformityCounts() {
        return surveillanceReportsService.getNonconformityCounts();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getOpenNonconformityCountsByAcb() {
        return surveillanceReportsService.getOpenNonconformityCountsByAcb();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getListingsWithOpenNonconformity() {
        return surveillanceReportsService.getListingsWithOpenNonconformity();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getOpenCapCountsByAcb() {
        return surveillanceReportsService.getOpenCapCountsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getClosedCapCountsByAcb() {
        return surveillanceReportsService.getClosedCapCountsByAcb();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getListingsWithOpenCap() {
        return surveillanceReportsService.getListingsWithOpenCap();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getListingsWithClosedCap() {
        return surveillanceReportsService.getListingsWithClosedCap();
    }

    @Synchronized("lock")
    public CapCounts getCapCounts() {
        return surveillanceReportsService.getCapCounts();
    }

    @Synchronized("lock")
    public UniqueDeveloperCount getUniqueDeveloperCount() {
        return developerReportsService.getUniqueDeveloperCount();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getDeveloperCountsWithActiveListingsByAcb() {
        return developerReportsService.getDeveloperCountsWithActiveListingsByAcb();
    }

    @Synchronized("lock")
    public List<DeveloperSearchResult> getDevelopersWithActiveListingsByAcb() {
        return developerReportsService.getDevelopersWithActiveListingsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getDeveloperCountsWithWithdrawnListingsByAcb() {
        return developerReportsService.getDeveloperCountsWithWithdrawnListingsByAcb();
    }

    @Synchronized("lock")
    public List<DeveloperSearchResult> getDevelopersWithWithdrawnListingsByAcb() {
        return developerReportsService.getDevelopersWithWithdrawnListingsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getDeveloperCountsWithSuspendedListingsByAcb() {
        return developerReportsService.getDeveloperCountsWithSuspendedListingsByAcb();
    }

    @Synchronized("lock")
    public List<DeveloperSearchResult> getDevelopersWithSuspendedListingsByAcb() {
        return developerReportsService.getDevelopersWithSuspendedListingsByAcb();
    }

    @Synchronized("lock")
    public UniqueProductCount getUniqueProductCount() {
        return productReportsService.getUniqueProductCount();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getActiveProdutCountsByAcb() {
        return productReportsService.getActiveProductCountsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getWithdrawnProdutCountsByAcb() {
        return productReportsService.getWithdrawnProductCountsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getSuspendedProdutCountsByAcb() {
        return productReportsService.getSuspendedProductCountsByAcb();
    }

    @Synchronized("lock")
    public List<ProductByAcb> getActiveProductsAndAcb() {
        return productReportsService.getActiveProductsAndAcb();
    }

    @Synchronized("lock")
    public List<ProductByAcb> getWithdrawnProductsAndAcb() {
        return productReportsService.getWithdrawnProductsAndAcb();
    }

    @Synchronized("lock")
    public List<ProductByAcb> getSuspendedProductsAndAcb() {
        return productReportsService.getSuspendedProductsAndAcb();
    }

    @Synchronized("lock")
    public UniqueListingCount getUniqueListingCount() {
        return listingReportsService.getUniqueListingCount();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getActiveListingCountsByAcb() {
        return listingReportsService.getActiveListingCountsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getWithdrawnListingCountsByAcb() {
        return listingReportsService.getWithdrawnListingCountsByAcb();
    }

    @Synchronized("lock")
    public List<CertificationBodyStatistic> getSuspendedListingCountsByAcb() {
        return listingReportsService.getSuspendedListingCountsByAcb();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getActiveListings() {
        return listingReportsService.getActiveListings();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getWithdrawnListings() {
        return listingReportsService.getWithdrawnListings();
    }

    @Synchronized("lock")
    public List<ListingSearchResult> getSuspendedListings() {
        return listingReportsService.getSuspendedListings();
    }

    @Synchronized("lock")
    public DirectReviewCounts getDirectReviewCounts() {
        return directReviewReportsService.getDirectReviewCounts();
    }

    @Synchronized("lock")
    public List<DirectReview> getDirectReviews() {
        return directReviewReportsService.getDirectReviews();
    }

    @Synchronized("lock")
    public CriteriaAttributeReportService getCriteriaAttributeAttributeService() {
        return criteriaAttributeReportService;
    }

    @Synchronized("lock")
    public QuestionableUrlReportService getQuestionableUrlService() {
        return questionableUrlReportService;
    }

    @Synchronized("lock")
    public QuestionableActivityReportService getQuestionableActivityService() {
        return questionableActivityReportService;
    }

    @Synchronized("lock")
    public CriteriaUpToDateReportService getCriteriaAttributeUpToDateService() {
        return criteriaUpToDateReportService;
    }

    @Synchronized("lock")
    public ListingAttributeReportService getListingAttributeService() {
        return listingAttributeReportService;
    }

    @Synchronized("lock")
    public List<UrlUptimeMonitorEx> getUrlUptimeMonitors(Integer numDaysAgoMin, Integer numDaysAgoMax)
        throws ValidationException {
        return serviceBaseUrlListReportService.getUrlUptimeMonitors(numDaysAgoMin, numDaysAgoMax);
    }

    @Synchronized("lock")
    public List<UrlUptimeMonitorSummary> getUrlUptimeMonitorsSummaries(Integer numDaysAgoMin, Integer numDaysAgoMax)
        throws ValidationException {
        return serviceBaseUrlListReportService.getUrlUptimeMonitorsSummaries(numDaysAgoMin, numDaysAgoMax);
    }

    @Synchronized("lock")
    public RealWorldTestingReportDataService getRealWorldTestingReportDataService() {
        return realWorldTestingReportDataService;
    }

    @Synchronized("lock")
    public AttestationReportService getAttestationReportService() {
        return attestationReportService;
    }

    @Synchronized("lock")
    public RwtResultsReportService getRwtResultsReportService() {
        return rwtResultsReportService;
    }

    @Synchronized("lock")
    public SbulReportService getSbulReportService() {
        return sbulReportService;
    }

    @Synchronized("lock")
    public SvapReportService getSvapReportService() {
        return svapReportService;
    }

    @Synchronized("lock")
    public NonconformityReportService getNonconformityReportService() {
        return nonconformityReportService;
    }

    @Synchronized("lock")
    public ImportantDateReportService getImportantDateReportService() {
        return importantDateReportService;
    }
}
