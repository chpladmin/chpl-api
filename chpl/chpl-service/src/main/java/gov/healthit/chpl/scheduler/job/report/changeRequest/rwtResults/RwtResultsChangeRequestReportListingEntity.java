package gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults;

import gov.healthit.chpl.changerequest.domain.ChangeRequestStatus;
import gov.healthit.chpl.changerequest.domain.ChangeRequestStatusType;
import gov.healthit.chpl.changerequest.entity.ChangeRequestStatusEntity;
import gov.healthit.chpl.entity.EntityAudit;
import gov.healthit.chpl.search.domain.ListingSearchResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@ToString
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "rwt_results_change_request_report_listing")
public class RwtResultsChangeRequestReportListingEntity extends EntityAudit {
    private static final long serialVersionUID = -7652666871213567339L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(optional = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "rwt_results_change_request_report_id")
    private RwtResultsChangeRequestReportEntity rwtResultsChangeRequestSummaryReport;

    @OneToOne(optional = true, fetch = FetchType.LAZY)
    @Column(name = "listing_id")
    private Long listingId;

    @OneToOne(optional = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_status_id", nullable = true)
    private ChangeRequestStatusEntity changeRequestStatus;

    public RwtResultsChangeRequestListingReport toDomain() {
        return RwtResultsChangeRequestListingReport.builder()
                .id(this.id)
                .rwtResultsChangeRequestSummary(this.rwtResultsChangeRequestSummaryReport.toDomain())
                .listing(ListingSearchResult.builder()
                        .id(listingId)
                        .build())
                .changeRequestStatus(this.changeRequestStatus == null
                        ? ChangeRequestStatus.builder()
                                .changeRequestStatusType(ChangeRequestStatusType.builder().id(-1L).name("No Submission") .build())
                                .build()
                        : this.changeRequestStatus.toDomain())
                .build();
    }
}
