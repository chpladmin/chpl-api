package gov.healthit.chpl.upload.listing.validation.reviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.ff4j.FF4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import gov.healthit.chpl.domain.CertifiedProductSearchDetails;
import gov.healthit.chpl.exception.EntityRetrievalException;
import gov.healthit.chpl.service.CertificationCriterionService;
import gov.healthit.chpl.util.CertificationResultRules;
import gov.healthit.chpl.util.ErrorMessageUtil;
import gov.healthit.chpl.util.ValidationUtils;
import gov.healthit.chpl.validation.listing.reviewer.ConformanceMethodReviewer;
import gov.healthit.chpl.validation.listing.reviewer.edition2015.SedG32015Reviewer;

public class CertificationResultReviewerTest {
    private static final String MISSING_CERT_RESULTS = "At least one certification result is required for the listing.";

    private ErrorMessageUtil msgUtil;
    private CertificationResultReviewer reviewer;

    @BeforeEach
    public void before() throws EntityRetrievalException {
        msgUtil = Mockito.mock(ErrorMessageUtil.class);

        Mockito.when(msgUtil.getMessage("listing.missingCertificationResults"))
            .thenReturn(MISSING_CERT_RESULTS);

        reviewer = new CertificationResultReviewer(Mockito.mock(UnavailableCriteriaReviewer.class),
                Mockito.mock(CriteriaReviewer.class),
                Mockito.mock(PrivacyAndSecurityFrameworkReviewer.class),
                Mockito.mock(AdditionalSoftwareReviewer.class),
                Mockito.mock(TestToolReviewer.class),
                Mockito.mock(TestDataReviewer.class),
                Mockito.mock(ConformanceMethodReviewer.class),
                Mockito.mock(CodeSetAsOfCertificationDayReviewer.class),
                Mockito.mock(FunctionalityTestedAsOfCertificationDayReviewer.class),
                Mockito.mock(StandardAsOfCertificationDayReviewer.class),
                Mockito.mock(TestStandardReviewer.class),
                Mockito.mock(OptionalStandardReviewer.class),
                Mockito.mock(SvapReviewer.class),
                Mockito.mock(SvapIcsReviewer.class),
                Mockito.mock(UnattestedCriteriaWithDataReviewer.class),
                Mockito.mock(SedG32015Reviewer.class),
                Mockito.mock(CertificationResultRules.class),
                new ValidationUtils(Mockito.mock(CertificationCriterionService.class)),
                msgUtil,
                Mockito.mock(FF4j.class));
    }

    @Test
    public void review_nullCertificationResults_hasError() {
        CertifiedProductSearchDetails listing = CertifiedProductSearchDetails.builder().build();
        listing.setCertificationResults(null);
        reviewer.review(listing);

        assertNull(listing.getCertificationResults());
        assertEquals(0, listing.getWarningMessages().size());
        assertEquals(1, listing.getErrorMessages().size());
        assertTrue(listing.getErrorMessages().contains(MISSING_CERT_RESULTS));
    }

    @Test
    public void review_EmptyCertificationResults_noError() {
        CertifiedProductSearchDetails listing = CertifiedProductSearchDetails.builder().build();
        listing.setCertificationResults(Collections.emptyList());
        reviewer.review(listing);

        assertNotNull(listing.getCertificationResults());
        assertEquals(0, listing.getCertificationResults().size());
        assertEquals(0, listing.getWarningMessages().size());
        assertEquals(1, listing.getErrorMessages().size());
        assertTrue(listing.getErrorMessages().contains(MISSING_CERT_RESULTS));
    }
}
