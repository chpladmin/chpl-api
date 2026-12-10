package gov.healthit.chpl.scheduler.job.report.changeRequest.sbul;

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
public class SbulChangeRequestListingReport {
    private Long id;
    private SbulChangeRequestSummary sbulChangeRequestSummary;
    private ListingSearchResult listing;
    private ChangeRequestStatus changeRequestStatus;
}
