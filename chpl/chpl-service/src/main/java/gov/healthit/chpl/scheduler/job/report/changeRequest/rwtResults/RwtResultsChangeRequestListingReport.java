package gov.healthit.chpl.scheduler.job.report.changeRequest.rwtResults;

import gov.healthit.chpl.changerequest.domain.ChangeRequestStatus;
import gov.healthit.chpl.search.domain.ListingSearchResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RwtResultsChangeRequestListingReport {
    private Long id;
    private RwtResultsChangeRequestSummary rwtResultsChangeRequestSummary;
    private ListingSearchResult listing;
    private ChangeRequestStatus changeRequestStatus;
}
