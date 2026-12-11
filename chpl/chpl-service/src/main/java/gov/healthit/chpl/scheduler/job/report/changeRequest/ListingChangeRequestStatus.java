package gov.healthit.chpl.scheduler.job.report.changeRequest;

import java.util.List;

import gov.healthit.chpl.changerequest.domain.ChangeRequestStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ListingChangeRequestStatus {
    private Long listingId;
    private List<Long> acbIds;
    private ChangeRequestStatus changeRequestStatus;
}
