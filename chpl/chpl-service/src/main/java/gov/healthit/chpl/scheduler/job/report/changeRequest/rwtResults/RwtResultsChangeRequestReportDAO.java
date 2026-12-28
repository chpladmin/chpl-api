package gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults;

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

@Log4j2(topic = "rwtResultsChangeRequestReportCreatorJobLogger")
@Component
public class RwtResultsChangeRequestReportDAO extends BaseDAOImpl {

    private ListingSearchService listingSearchService;

    @Autowired
    public RwtResultsChangeRequestReportDAO(ListingSearchService listingSearchService) {
        this.listingSearchService = listingSearchService;
    }

    public List<RwtResultsChangeRequestSummary> getAllReports() {
        Query query = entityManager.createQuery("SELECT entities "
                + "FROM RwtResultsChangeRequestReportEntity entities "
                + "WHERE (NOT deleted = true)", RwtResultsChangeRequestReportEntity.class);
        List<RwtResultsChangeRequestReportEntity> entities = query.getResultList();
        return entities.stream()
                .map(entity -> entity.toDomain())
                .toList();
    }

    public List<RwtResultsChangeRequestListingReport> getListingStatusesForReport(LocalDate reportingWindowStart, LocalDate reportingWindowEnd) {
        Query query = entityManager.createQuery("SELECT entities "
                + "FROM RwtResultsChangeRequestReportListingEntity entities "
                + "LEFT JOIN FETCH entities.rwtResultsChangeRequestSummaryReport summaryReport "
                + "LEFT JOIN FETCH entities.changeRequestStatus "
                + "WHERE (NOT entities.deleted = true) "
                + "AND summaryReport.reportDate >= :reportingWindowStart "
                + "AND summaryReport.reportDate <= :reportingWindowEnd",
                RwtResultsChangeRequestReportListingEntity.class);
        query.setParameter("reportingWindowStart", reportingWindowStart);
        query.setParameter("reportingWindowEnd", reportingWindowEnd);

        List<RwtResultsChangeRequestReportListingEntity> entities = query.getResultList();
        List<RwtResultsChangeRequestListingReport> reports = entities.stream()
                .map(entity -> entity.toDomain())
                .toList();
        reports.stream()
            .forEach(report -> {
                fillInListing(report);
            });
        return reports;
    }

    private void fillInListing(RwtResultsChangeRequestListingReport report) {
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
            List<RwtResultsChangeRequestReportListingEntity> listingEntitiesForReport = getListingEntitiesByReport(entity.getId());
            listingEntitiesForReport.forEach(listingEntity -> {
                listingEntity.setDeleted(true);
                update(listingEntity);
            });
        });
    }

    public void save(List<RwtResultsChangeRequestSummary> crReports) {
        crReports.forEach(crReport -> {
            RwtResultsChangeRequestReportEntity entity = RwtResultsChangeRequestReportEntity.builder()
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
                insertRwtResultsChangeRequestReportListing(entity, crReport.getListingsWithApprovedRwtResultsChangeRequests());
                insertRwtResultsChangeRequestReportListing(entity, crReport.getListingsWithPendingAcbActionRwtResultsChangeRequests());
                insertRwtResultsChangeRequestReportListing(entity, crReport.getListingsWithPendingDeveloperActionRwtResultsChangeRequests());
                insertRwtResultsChangeRequestReportListing(entity, crReport.getListingsWithNoSubmissionRwtResultsChangeRequests());
            }
        });
    }

    private void insertRwtResultsChangeRequestReportListing(RwtResultsChangeRequestReportEntity crReportEntity,
            List<ListingChangeRequestStatus> listingsWithChangeRequestStatus) {

        listingsWithChangeRequestStatus.forEach(lwcrs -> {
            RwtResultsChangeRequestReportListingEntity entity = RwtResultsChangeRequestReportListingEntity.builder()
                    .changeRequestStatus(lwcrs.getChangeRequestStatus() == null ? null  : ChangeRequestStatusEntity.builder()
                            .id(lwcrs.getChangeRequestStatus().getId())
                            .build())
                    .listingId(lwcrs.getListingId())
                    .rwtResultsChangeRequestSummaryReport(RwtResultsChangeRequestReportEntity.builder()
                            .id(crReportEntity.getId())
                            .build())
                    .build();
            create(entity);
        });
    }

    private List<RwtResultsChangeRequestReportEntity> getSummaryEntitiesByDate(LocalDate date) {
        Query query = entityManager.createQuery(
                "from RwtResultsChangeRequestReportEntity where (NOT deleted = true) and reportDate = :date", RwtResultsChangeRequestReportEntity.class);
        query.setParameter("date", date);
        return query.getResultList();
    }

    private List<RwtResultsChangeRequestReportListingEntity> getListingEntitiesByReport(Long reportId) {
        Query query = entityManager.createQuery("SELECT entities "
                + "FROM RwtResultsChangeRequestReportListingEntity entities "
                + "WHERE (NOT entities.deleted = true) "
                + "AND entities.rwtResultsChangeRequestSummaryReport.id = :reportId",
                RwtResultsChangeRequestReportListingEntity.class);
        query.setParameter("reportId", reportId);
        return query.getResultList();
    }
}
