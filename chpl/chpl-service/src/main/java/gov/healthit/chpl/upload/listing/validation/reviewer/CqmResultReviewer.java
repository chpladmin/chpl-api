package gov.healthit.chpl.upload.listing.validation.reviewer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import gov.healthit.chpl.cqm.CQMResultDetails;
import gov.healthit.chpl.domain.CertifiedProductSearchDetails;
import gov.healthit.chpl.util.ErrorMessageUtil;
import gov.healthit.chpl.validation.listing.reviewer.Reviewer;
import gov.healthit.chpl.validation.listing.reviewer.edition2015.AttestedCriteriaCqmReviewer;
import gov.healthit.chpl.validation.listing.reviewer.edition2015.CqmAttestedCriteriaReviewer;

@Component
public class CqmResultReviewer implements Reviewer {
    private CqmAttestedCriteriaReviewer cqmAttestedCriteriaReviewer;
    private AttestedCriteriaCqmReviewer attestedCriteriaCqmReviewer;
    private ErrorMessageUtil msgUtil;

    @Autowired
    @SuppressWarnings("checkstyle:parameternumber")
    public CqmResultReviewer(@Qualifier("cqmAttestedCriteriaReviewer") CqmAttestedCriteriaReviewer cqmAttestedCriteriaReviewer,
            @Qualifier("attestedCriteriaCqmReviewer") AttestedCriteriaCqmReviewer attestedCriteriaCqmReviewer,
            ErrorMessageUtil msgUtil) {
        this.cqmAttestedCriteriaReviewer = cqmAttestedCriteriaReviewer;
        this.attestedCriteriaCqmReviewer = attestedCriteriaCqmReviewer;
        this.msgUtil = msgUtil;
    }

    @Override
    public void review(CertifiedProductSearchDetails listing) {
        List<CQMResultDetails> cqmsToRemove = new ArrayList<CQMResultDetails>();
        if (!CollectionUtils.isEmpty(listing.getCqmResults())) {
            listing.getCqmResults().stream()
                    .filter(cqmResult -> BooleanUtils.isTrue(cqmResult.getSuccess()))
                    .forEach(cqmResult -> {
                        reviewCqmResultRequiredFields(listing, cqmResult, cqmsToRemove);
                    });
            listing.getCqmResults().removeAll(cqmsToRemove);
        }

        cqmAttestedCriteriaReviewer.review(listing);
        attestedCriteriaCqmReviewer.review(listing);

        //the above reviewers might have removed cqm criteria so here is where we should put the check for
        //the presence of mapped criteria
        //TODO is this right to do? What about existing listings where all the criteria are removed with c4?
        cqmsToRemove.clear();
        if (!CollectionUtils.isEmpty(listing.getCqmResults())) {
            listing.getCqmResults().stream()
                    .filter(cqmResult -> BooleanUtils.isTrue(cqmResult.getSuccess()))
                    .forEach(cqmResult -> {
                        reviewCqmResultHasMappedCriteria(listing, cqmResult, cqmsToRemove);
                    });
            listing.getCqmResults().removeAll(cqmsToRemove);
        }
    }

    private void reviewCqmResultRequiredFields(CertifiedProductSearchDetails listing, CQMResultDetails cqmResult,
            List<CQMResultDetails> cqmsToRemove) {
        if (isMissingCmsIdButHasOtherData(cqmResult)) {
            listing.addWarningMessage(msgUtil.getMessage("listing.cqm.missingCmsId"));
            cqmsToRemove.add(cqmResult);
        } else if (!StringUtils.isEmpty(cqmResult.getCmsId())) {
            if (isMissingCqmCriterionId(cqmResult)) {
                listing.addWarningMessage(msgUtil.getMessage("listing.cqm.invalidCmsId", cqmResult.getCmsId()));
                cqmsToRemove.add(cqmResult);
            } else {
                if (CollectionUtils.isEmpty(cqmResult.getSuccessVersions())) {
                    listing.addDataErrorMessage(msgUtil.getMessage("listing.cqm.missingVersion", cqmResult.getCmsId()));
                } else {
                    reviewSuccessVersions(listing, cqmResult);
                }
            }
        }
    }

    private boolean isMissingCmsIdButHasOtherData(CQMResultDetails cqmResult) {
        return StringUtils.isEmpty(cqmResult.getCmsId())
                && (!CollectionUtils.isEmpty(cqmResult.getSuccessVersions()) || !CollectionUtils.isEmpty(cqmResult.getCriteria()));
    }

    private boolean isMissingCqmCriterionId(CQMResultDetails cqmResult) {
        return cqmResult.getCqmCriterionId() == null;
    }

    private void reviewSuccessVersions(CertifiedProductSearchDetails listing, CQMResultDetails cqmResult) {
        cqmResult.getSuccessVersions().stream()
                .filter(successVersion -> !inCqmAllVersions(successVersion, cqmResult.getAllVersions()))
                .forEach(invalidSuccessVersion -> listing.addDataErrorMessage(
                        msgUtil.getMessage("listing.cqm.invalidCqmVersion", cqmResult.getCmsId(), invalidSuccessVersion)));
    }

    private boolean inCqmAllVersions(String version, Collection<String> allVersions) {
        return allVersions.stream()
                .filter(ver -> ver.equals(version))
                .findAny().isPresent();
    }

    private void reviewCqmResultHasMappedCriteria(CertifiedProductSearchDetails listing, CQMResultDetails cqmResult,
            List<CQMResultDetails> cqmsToRemove) {
        if (cqmResult.getCmsId() != null && CollectionUtils.isEmpty(cqmResult.getCriteria())) {
            listing.addWarningMessage(msgUtil.getMessage("listing.cqm.missingMappedCriteria", cqmResult.getCmsId()));
            cqmsToRemove.add(cqmResult);
        }
    }
}
