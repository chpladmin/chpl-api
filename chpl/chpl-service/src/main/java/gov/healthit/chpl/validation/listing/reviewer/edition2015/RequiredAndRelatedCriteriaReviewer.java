package gov.healthit.chpl.validation.listing.reviewer.edition2015;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.ff4j.FF4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import gov.healthit.chpl.FeatureList;
import gov.healthit.chpl.certificationCriteria.CertificationCriterion;
import gov.healthit.chpl.domain.CertificationResult;
import gov.healthit.chpl.domain.CertifiedProductSearchDetails;
import gov.healthit.chpl.permissions.ResourcePermissionsFactory;
import gov.healthit.chpl.service.CertificationCriterionService;
import gov.healthit.chpl.service.CertificationCriterionService.Criteria2015;
import gov.healthit.chpl.util.ErrorMessageUtil;
import gov.healthit.chpl.util.Util;
import gov.healthit.chpl.util.ValidationUtils;
import gov.healthit.chpl.validation.listing.reviewer.PermissionBasedReviewer;

@Component("requiredAndRelatedCriteriaReviewer")
public class RequiredAndRelatedCriteriaReviewer extends PermissionBasedReviewer {

    private ErrorMessageUtil msgUtil;
    private CertificationCriterionService criterionService;
    private ValidationUtils validationUtils;
    private FF4j ff4j;

    @Autowired
    public RequiredAndRelatedCriteriaReviewer(CertificationCriterionService criterionService,
            ErrorMessageUtil msgUtil, ValidationUtils validationUtils,
            ResourcePermissionsFactory resourcePermissionsFactory,
            FF4j ff4j) {
        super(msgUtil, resourcePermissionsFactory);
        this.criterionService = criterionService;
        this.msgUtil = msgUtil;
        this.validationUtils = validationUtils;
        this.ff4j = ff4j;
    }

    @Override
    public void review(CertifiedProductSearchDetails listing) {
        List<CertificationCriterion> attestedCriteria = validationUtils.getAttestedCriteria(listing);

        checkAlwaysRequiredCriteria(listing, attestedCriteria);
        checkACriteriaHaveRequiredDependencies(listing, attestedCriteria);
        checkA4A9CriteriaHaveRequiredDependencies(listing, attestedCriteria);
        checkBCriteriaHaveRequiredDependencies(listing, attestedCriteria);
        checkB11HasRequiredDependencies(listing, attestedCriteria);
        checkB3B4RequiredDependency(listing, attestedCriteria);
        checkCCriteriaHaveRequiredDependencies(listing, attestedCriteria);
        checkE1CriterionHasRequiredDependencies(listing, attestedCriteria);
        checkE3CriterionHasRequiredDependencies(listing, attestedCriteria);
        checkFCriteriaHaveRequiredDependencies(listing, attestedCriteria);
        checkG6RequiredDependencies(listing, attestedCriteria);
        checkG7G9G10RequiredDependencies(listing, attestedCriteria);
        checkG31J20RequiredDependencies(listing, attestedCriteria);
        checkG33J21RequiredDependencies(listing, attestedCriteria);
        checkHCriteriaHaveRequiredDependencies(listing, attestedCriteria);
        checkH1PlusB1Criteria(listing, attestedCriteria);
    }

    private void checkAlwaysRequiredCriteria(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        CertificationCriterion g4 = criterionService.get(Criteria2015.G_4);
        CertificationCriterion g5 = criterionService.get(Criteria2015.G_5);
        if (!isInList(g4, attestedCriteria)) {
            listing.addBusinessErrorMessage(msgUtil.getMessage("listing.criteriaRequired", Util.formatCriteriaNumber(g4)));
        }
        if (!isInList(g5, attestedCriteria)) {
            listing.addBusinessErrorMessage(msgUtil.getMessage("listing.criteriaRequired", Util.formatCriteriaNumber(g5)));
        }
    }

    private void checkACriteriaHaveRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        final List<CertificationCriterion> aCriteria = Stream.of(
                criterionService.get(Criteria2015.A_1),
                criterionService.get(Criteria2015.A_2),
                criterionService.get(Criteria2015.A_3),
                criterionService.get(Criteria2015.A_5),
                criterionService.get(Criteria2015.A_12),
                criterionService.get(Criteria2015.A_14),
                criterionService.get(Criteria2015.A_15))
                .collect(Collectors.toList());

        List<CertificationCriterion> requiredByACriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_4),
                criterionService.get(Criteria2015.D_5),
                criterionService.get(Criteria2015.D_6),
                criterionService.get(Criteria2015.D_7))
                .collect(Collectors.toList());

        List<CertificationCriterion> attestedActiveACriteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, aCriteria))
                .collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(attestedActiveACriteria)) {
            requiredByACriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.joinListGrammatically(attestedActiveACriteria.stream().map(crit -> Util.formatCriteriaNumber(crit)).toList()),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkA4A9CriteriaHaveRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        final List<CertificationCriterion> aCriteriaWithExceptions = Stream.of(
                criterionService.get(Criteria2015.A_4),
                criterionService.get(Criteria2015.A_9))
                .collect(Collectors.toList());
        List<CertificationCriterion> requiredByACriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_5),
                criterionService.get(Criteria2015.D_6),
                criterionService.get(Criteria2015.D_7))
                .collect(Collectors.toList());

        List<CertificationCriterion> a4a9AttestedCriteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, aCriteriaWithExceptions))
                .collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(a4a9AttestedCriteria)) {
            requiredByACriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.joinListGrammatically(a4a9AttestedCriteria.stream().map(crit -> Util.formatCriteriaNumber(crit)).toList()),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkBCriteriaHaveRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> bCriteria = Stream.of(
                criterionService.get(Criteria2015.B_1_CURES),
                criterionService.get(Criteria2015.B_2_CURES),
                criterionService.get(Criteria2015.B_3_CURES),
                criterionService.get(Criteria2015.B_6),
                criterionService.get(Criteria2015.B_7_CURES),
                criterionService.get(Criteria2015.B_8_CURES),
                criterionService.get(Criteria2015.B_9_CURES))
                .collect(Collectors.toList());
        List<CertificationCriterion> requiredByBCriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_5),
                criterionService.get(Criteria2015.D_6),
                criterionService.get(Criteria2015.D_7),
                criterionService.get(Criteria2015.D_8))
                .collect(Collectors.toList());

        List<CertificationCriterion> attestedActiveBCriteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, bCriteria))
                .collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(attestedActiveBCriteria)) {
            requiredByBCriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.joinListGrammatically(attestedActiveBCriteria.stream().map(crit -> Util.formatCriteriaNumber(crit)).toList()),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkB11HasRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        CertificationCriterion b11 = criterionService.get(Criteria2015.B_11);
        List<CertificationCriterion> requiredByBCriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_5),
                criterionService.get(Criteria2015.D_6),
                criterionService.get(Criteria2015.D_7),
                //After Jan 2028, these two D-criteria should be removed from this list.
                //The ID for b11 (which is 210) should be added to the property "privacyAndSecurityCriteria"
                //in environment.properties. At that point, the PrivacyAndSecurityCriteriaReviewer will
                //handle the d12/d13 check as it does for all other criteria.
                criterionService.get(Criteria2015.D_12),
                criterionService.get(Criteria2015.D_13))
                .collect(Collectors.toList());

        CertificationResult b11CertResult = listing.getCertificationResults().stream()
            .filter(certResult -> certResult.getCriterion().getId().equals(b11.getId()))
            .findAny()
            .orElse(null);
        //After Jan 2028, this logic should be changed to not consider the presence of P&S Framework value.
        //The error message should be changed to listing.criteria.complementaryCriteriaRequired
        //and the listing.criteria.complementaryCriteriaRequiredB11 error message should be deleted from the
        //errors.properties file.
        if (b11CertResult != null && !StringUtils.isEmpty(b11CertResult.getPrivacySecurityFramework())) {
            requiredByBCriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequiredB11",
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkB3B4RequiredDependency(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        if (!ff4j.check(FeatureList.HTI_4_2028_01_01)) {
            return;
        }

        CertificationCriterion b3 = criterionService.get(Criteria2015.B_3_CURES);
        CertificationCriterion b4 = criterionService.get(Criteria2015.B_4_HTI4);
        boolean attestsB3 = isInList(b3, attestedCriteria);
        boolean attestsB4 = isInList(b4, attestedCriteria);

        if (attestsB3 && !attestsB4) {
            listing.addBusinessErrorMessage(
                    msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                            Util.formatCriteriaNumber(b3),
                            Util.formatCriteriaNumber(b4)));
        }
    }

    private void checkCCriteriaHaveRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> cCriteria = Stream.of(
                criterionService.get(Criteria2015.C_1),
                criterionService.get(Criteria2015.C_2),
                criterionService.get(Criteria2015.C_3_CURES),
                criterionService.get(Criteria2015.C_4))
                .collect(Collectors.toList());

        List<CertificationCriterion> requiredByCCriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_5))
                .collect(Collectors.toList());

        List<CertificationCriterion> attestedActiveCCriteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, cCriteria))
                .collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(attestedActiveCCriteria)) {
            requiredByCCriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.joinListGrammatically(attestedActiveCCriteria.stream().map(crit -> Util.formatCriteriaNumber(crit)).toList()),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkE1CriterionHasRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> requiredByE1Criteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_5),
                criterionService.get(Criteria2015.D_7),
                criterionService.get(Criteria2015.D_9))
                .collect(Collectors.toList());
        CertificationCriterion e1Cures = criterionService.get(Criteria2015.E_1_CURES);

        boolean hasE1Cures = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> attestedCriterion.getId().equals(e1Cures.getId()))
                .findAny().isPresent();

        if (hasE1Cures) {
            requiredByE1Criteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.formatCriteriaNumber(e1Cures),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkE3CriterionHasRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> requiredByE3Criterion = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_5),
                criterionService.get(Criteria2015.D_9))
                .collect(Collectors.toList());
        CertificationCriterion e3 = criterionService.get(Criteria2015.E_3);

        if (e3.isRemoved()) {
            return;
        }

        boolean hasE3Criteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> attestedCriterion.getId().equals(e3.getId()))
                .findAny().isPresent();

        if (hasE3Criteria) {
            requiredByE3Criterion.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.formatCriteriaNumber(e3),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkFCriteriaHaveRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> fCriteria = Stream.of(
                criterionService.get(Criteria2015.F_1),
                criterionService.get(Criteria2015.F_2),
                criterionService.get(Criteria2015.F_3),
                criterionService.get(Criteria2015.F_4),
                criterionService.get(Criteria2015.F_5_CURES),
                criterionService.get(Criteria2015.F_6),
                criterionService.get(Criteria2015.F_7))
                .collect(Collectors.toList());

        List<CertificationCriterion> requiredByFCriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES),
                criterionService.get(Criteria2015.D_7))
                .collect(Collectors.toList());

        List<CertificationCriterion> attestedActiveFCriteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, fCriteria))
                .collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(attestedActiveFCriteria)) {
            requiredByFCriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.joinListGrammatically(attestedActiveFCriteria.stream().map(crit -> Util.formatCriteriaNumber(crit)).toList()),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkG6RequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        CertificationCriterion g6 = criterionService.get(Criteria2015.G_6_CURES);
        if (g6.isRemoved()) {
            return;
        }
        List<CertificationCriterion> criteriaRequiringG6 = Stream.of(
                criterionService.get(Criteria2015.B_1_OLD),
                criterionService.get(Criteria2015.B_1_CURES),
                criterionService.get(Criteria2015.B_2_OLD),
                criterionService.get(Criteria2015.B_2_CURES),
                criterionService.get(Criteria2015.B_4_OLD),
                criterionService.get(Criteria2015.B_6),
                criterionService.get(Criteria2015.B_9_OLD),
                criterionService.get(Criteria2015.B_9_CURES),
                criterionService.get(Criteria2015.E_1_OLD),
                criterionService.get(Criteria2015.E_1_CURES),
                criterionService.get(Criteria2015.G_9_OLD),
                criterionService.get(Criteria2015.G_9_CURES))
                .collect(Collectors.toList());

        List<CertificationCriterion> presentAttestedG6Criteria = attestedCriteria.stream()
                .filter(cert -> cert.isRemoved() == null || cert.isRemoved().equals(Boolean.FALSE))
                .filter(cert -> isInList(cert, criteriaRequiringG6))
                .collect(Collectors.<CertificationCriterion> toList());
        List<CertificationCriterion> removedAttestedG6Criteria = attestedCriteria.stream()
                .filter(cert -> cert.isRemoved() != null && cert.isRemoved().equals(Boolean.TRUE))
                .filter(cert -> isInList(cert, criteriaRequiringG6))
                .collect(Collectors.<CertificationCriterion> toList());
        boolean hasG6 = isInList(g6, attestedCriteria);

        if (presentAttestedG6Criteria != null && presentAttestedG6Criteria.size() > 0 && !hasG6) {
            listing.addBusinessErrorMessage(msgUtil.getMessage("listing.criteriaRequired", Util.formatCriteriaNumber(g6)));
        }
        if (removedAttestedG6Criteria != null && removedAttestedG6Criteria.size() > 0
                && (presentAttestedG6Criteria == null || presentAttestedG6Criteria.size() == 0)
                && !hasG6) {
            addListingWarningByPermission(listing, msgUtil.getMessage("listing.criteriaRequired", Util.formatCriteriaNumber(g6)));
        }
    }

    private void checkG7G9G10RequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> g7g9g10Criteria = Stream.of(
                criterionService.get(Criteria2015.G_7),
                criterionService.get(Criteria2015.G_9_CURES),
                criterionService.get(Criteria2015.G_10))
                .collect(Collectors.toList());
        List<CertificationCriterion> d2OrD10Criteria = Stream.of(
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_10_CURES))
                .collect(Collectors.toList());
        List<CertificationCriterion> d1AndD9Criteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_9))
                .collect(Collectors.toList());

        boolean hasAnyNonRemovedG7G9G10Criteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, g7g9g10Criteria))
                .findAny().isPresent();

        if (hasAnyNonRemovedG7G9G10Criteria) {
            String g7G9G10 = g7g9g10Criteria.stream()
                    .map(criterion -> Util.formatCriteriaNumber(criterion))
                    .collect(Collectors.joining(" or "));
            d1AndD9Criteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired", g7G9G10, Util.formatCriteriaNumber(missingRequiredCriterion))));
            if (!isAnyInList(d2OrD10Criteria, attestedCriteria)) {
                String d2D10 = d2OrD10Criteria.stream()
                        .map(criterion -> Util.formatCriteriaNumber(criterion))
                        .collect(Collectors.joining(" or "));
                listing.addBusinessErrorMessage(
                        msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired", g7G9G10, d2D10));
            }
        }
    }

    private void checkG31J20RequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        CertificationCriterion g31 = criterionService.get(Criteria2015.G_31);
        CertificationCriterion j20 = criterionService.get(Criteria2015.J_20);

        boolean attestsG31 = isInList(g31, attestedCriteria);
        boolean attestsJ20 = isInList(j20, attestedCriteria);

        if (attestsG31 && !g31.isRemoved() && !attestsJ20) {
            listing.addBusinessErrorMessage(
                    msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                            Util.formatCriteriaNumber(g31),
                            Util.formatCriteriaNumber(j20)));
        }
    }

    private void checkG33J21RequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        CertificationCriterion g33 = criterionService.get(Criteria2015.G_33);
        CertificationCriterion j21 = criterionService.get(Criteria2015.J_21);

        boolean attestsG33 = isInList(g33, attestedCriteria);
        boolean attestsJ21 = isInList(j21, attestedCriteria);

        if (attestsG33 && !g33.isRemoved() && !attestsJ21) {
            listing.addBusinessErrorMessage(
                    msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                            Util.formatCriteriaNumber(g33),
                            Util.formatCriteriaNumber(j21)));
        }
    }

    private void checkHCriteriaHaveRequiredDependencies(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        List<CertificationCriterion> hCriteria = Stream.of(
                criterionService.get(Criteria2015.H_1),
                criterionService.get(Criteria2015.H_2))
                .collect(Collectors.toList());
        List<CertificationCriterion> requiredByHCriteria = Stream.of(
                criterionService.get(Criteria2015.D_1),
                criterionService.get(Criteria2015.D_2_CURES),
                criterionService.get(Criteria2015.D_3_CURES))
                .collect(Collectors.toList());

        List<CertificationCriterion> attestedActiveHCriteria = attestedCriteria.stream()
                .filter(attestedCriterion -> BooleanUtils.isFalse(attestedCriterion.isRemoved()))
                .filter(attestedCriterion -> isInList(attestedCriterion, hCriteria))
                .collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(attestedActiveHCriteria)) {
            requiredByHCriteria.stream()
                    .filter(requiredCriterion -> BooleanUtils.isFalse(requiredCriterion.isRemoved()))
                    .filter(requiredCriterion -> !isInList(requiredCriterion, attestedCriteria))
                    .forEach(missingRequiredCriterion -> listing.addBusinessErrorMessage(
                            msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                                    Util.joinListGrammatically(attestedActiveHCriteria.stream().map(crit -> Util.formatCriteriaNumber(crit)).toList()),
                                    Util.formatCriteriaNumber(missingRequiredCriterion))));
        }
    }

    private void checkH1PlusB1Criteria(CertifiedProductSearchDetails listing, List<CertificationCriterion> attestedCriteria) {
        CertificationCriterion h1 = criterionService.get(Criteria2015.H_1);
        CertificationCriterion b1Cures = criterionService.get(Criteria2015.B_1_CURES);

        boolean attestsH1 = isInList(h1, attestedCriteria);
        boolean attestsB1 = isInList(b1Cures, attestedCriteria);

        if (attestsH1 && !h1.isRemoved() && !attestsB1) {
            listing.addBusinessErrorMessage(
                    msgUtil.getMessage("listing.criteria.complementaryCriteriaRequired",
                            Util.formatCriteriaNumber(h1),
                            Util.formatCriteriaNumber(b1Cures)));
        }
    }

    private boolean isInList(CertificationCriterion criterionToLookFor, List<CertificationCriterion> criteriaList) {
        return criteriaList.stream()
                .filter(criterionFromList -> criterionFromList.getId().equals(criterionToLookFor.getId()))
                .findFirst().isPresent();
    }

    private boolean isAnyInList(List<CertificationCriterion> criteriaToLookFor, List<CertificationCriterion> criteriaList) {
        List<Long> criteriaIdsToLookFor = criteriaToLookFor.stream()
                .map(criterion -> criterion.getId())
                .collect(Collectors.toList());
        return criteriaList.stream()
                .filter(criterionFromList -> criteriaIdsToLookFor.contains(criterionFromList.getId()))
                .findFirst().isPresent();
    }
}
