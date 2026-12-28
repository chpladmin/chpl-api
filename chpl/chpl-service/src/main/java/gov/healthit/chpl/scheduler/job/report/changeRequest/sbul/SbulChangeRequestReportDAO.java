package gov.healthit.chpl.scheduler.job.report.changeRequest.sbul;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import gov.healthit.chpl.changerequest.entity.ChangeRequestStatusEntity;
import gov.healthit.chpl.dao.impl.BaseDAOImpl;
import gov.healthit.chpl.entity.CertificationBodyEntity;
import gov.healthit.chpl.scheduler.job.report.changeRequest.ListingChangeRequestStatus;
import gov.healthit.chpl.search.ListingSearchService;
import gov.healthit.chpl.search.domain.ListingSearchResult;
import jakarta.persistence.Query;
import lombok.extern.log4j.Log4j2;

@Log4j2(topic = "sbulChangeRequestReportCreatorJobLogger")
@Component
public class SbulChangeRequestReportDAO extends BaseDAOImpl {

    private ListingSearchService listingSearchService;

    @Autowired
    public SbulChangeRequestReportDAO(ListingSearchService listingSearchService) {
        this.listingSearchService = listingSearchService;
    }

    public List<SbulChangeRequestSummary> getAllReports() {
        Query query = entityManager.createQuery("SELECT entities "
                + "FROM SbulChangeRequestReportEntity entities "
                + "WHERE (NOT deleted = true)", SbulChangeRequestReportEntity.class);
        List<SbulChangeRequestReportEntity> entities = query.getResultList();

        return entities.stream()
                .map(entity -> entity.toDomain())
                .toList();
    }

    public List<SbulChangeRequestListingReport> getListingStatusesForReport(LocalDate reportingWindowStart, LocalDate reportingWindowEnd) {
        Query query = entityManager.createQuery("SELECT entities "
                + "FROM SbulChangeRequestReportListingEntity entities "
                + "LEFT JOIN FETCH entities.sbulChangeRequestSummaryReport summaryReport "
                + "LEFT JOIN FETCH entities.changeRequestStatus "
                + "WHERE (NOT entities.deleted = true) "
                + "AND summaryReport.reportDate >= :reportingWindowStart "
                + "AND summaryReport.reportDate <= :reportingWindowEnd ",
                SbulChangeRequestReportListingEntity.class);
        query.setParameter("reportingWindowStart", reportingWindowStart);
        query.setParameter("reportingWindowEnd", reportingWindowEnd);
        List<SbulChangeRequestReportListingEntity> entities = query.getResultList();
        List<SbulChangeRequestListingReport> reports = entities.stream()
                .map(entity -> entity.toDomain())
                .toList();
        reports.stream()
            .forEach(report -> {
                fillInListing(report);
            });
        return reports;
    }

    private void fillInListing(SbulChangeRequestListingReport report) {
        if (report.getListing() != null && report.getListing().getId() != null) {
            ListingSearchResult listing = null;
            try {
                listing = listingSearchService.findListing(report.getListing().getId());
                report.setListing(listing);
            } catch (Exception ex) {
                LOGGER.error("No listing found with id " + report.getListing().getId());
            }
        }
    }

    public void deleteByReportDate(LocalDate date) {
        getSummaryEntitiesByDate(date).forEach(entity -> {
            entity.setDeleted(true);
            update(entity);
            List<SbulChangeRequestReportListingEntity> listingEntitiesForReport = getListingEntitiesByReport(entity.getId());
            listingEntitiesForReport.forEach(listingEntity -> {
                listingEntity.setDeleted(true);
                update(listingEntity);
            });
        });
    }

    public void save(List<SbulChangeRequestSummary> crReports) {
        crReports.forEach(crReport -> {
            SbulChangeRequestReportEntity entity = SbulChangeRequestReportEntity.builder()
                    .approvedCount(crReport.getApprovedCount())
                    .reportDate(crReport.getReportDate())
                    .reportingWindowStart(crReport.getReportingWindowStart())
                    .reportingWindowEnd(crReport.getReportingWindowEnd())
                    .certificationBody(crReport.getCertificationBody().getId() == 0L ? null : CertificationBodyEntity.builder()
                            .id(crReport.getCertificationBody().getId())
                            .build())
                    .applicableListingCount(crReport.getApplicableListingCount())
                    .noSubmissionInWindowCount(crReport.getNoSubmissionInWindowCount())
                    .pendingAcbActionCount(crReport.getPendingAcbActionCount())
                    .pendingDeveloperActionCount(crReport.getPendingDeveloperActionCount())
                    .build();
            create(entity);

            if (entity.getId() != null) {
                insertSbulChangeRequestReportListing(entity, crReport.getListingsWithApprovedSbulChangeRequests());
                insertSbulChangeRequestReportListing(entity, crReport.getListingsWithPendingAcbActionSbulChangeRequests());
                insertSbulChangeRequestReportListing(entity, crReport.getListingsWithPendingDeveloperActionSbulChangeRequests());
                insertSbulChangeRequestReportListing(entity, crReport.getListingsWithNoSbulChangeRequests());
            }
        });
    }

    private void insertSbulChangeRequestReportListing(SbulChangeRequestReportEntity crReportEntity,
            List<ListingChangeRequestStatus> listingsWithChangeRequestStatus) {

        listingsWithChangeRequestStatus.forEach(lwcrs -> {
            SbulChangeRequestReportListingEntity entity = SbulChangeRequestReportListingEntity.builder()
                    .changeRequestStatus(lwcrs.getChangeRequestStatus() == null ? null  : ChangeRequestStatusEntity.builder()
                            .id(lwcrs.getChangeRequestStatus().getId())
                            .build())
                    .listingId(lwcrs.getListingId())
                    .sbulChangeRequestSummaryReport(SbulChangeRequestReportEntity.builder()
                            .id(crReportEntity.getId())
                            .build())
                    .build();
            create(entity);
        });
    }

    private List<SbulChangeRequestReportEntity> getSummaryEntitiesByDate(LocalDate date) {
        Query query = entityManager.createQuery(
                "from SbulChangeRequestReportEntity where (NOT deleted = true) and reportDate = :date", SbulChangeRequestReportEntity.class);
        query.setParameter("date", date);
        return query.getResultList();
    }

    private List<SbulChangeRequestReportListingEntity> getListingEntitiesByReport(Long reportId) {
        Query query = entityManager.createQuery("SELECT entities "
                + "FROM SbulChangeRequestReportListingEntity entities "
                + "WHERE (NOT entities.deleted = true) "
                + "AND entities.sbulChangeRequestSummaryReport.id = :reportId",
                SbulChangeRequestReportListingEntity.class);
        query.setParameter("reportId", reportId);
        return query.getResultList();
    }
}
