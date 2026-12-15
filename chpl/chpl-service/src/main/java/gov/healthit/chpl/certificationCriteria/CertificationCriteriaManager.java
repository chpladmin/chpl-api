package gov.healthit.chpl.certificationCriteria;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.ff4j.FF4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gov.healthit.chpl.FeatureList;
import gov.healthit.chpl.caching.CacheNames;
import gov.healthit.chpl.certificationCriteria.CertificationCriterionWithAttributes.AllowedAttributes;
import gov.healthit.chpl.dao.CertificationCriterionDAO;
import gov.healthit.chpl.domain.CertifiedProductSearchDetails;
import gov.healthit.chpl.permissions.ResourcePermissionsFactory;
import gov.healthit.chpl.util.CertificationResultRules;
import gov.healthit.chpl.util.DateUtil;
import lombok.extern.log4j.Log4j2;

@Log4j2
@Service("certificationCriteriaManager")
public class CertificationCriteriaManager {
    private CertificationCriterionDAO certificationCriterionDao;
    private CertificationResultRules rules;
    private CertificationCriterionComparator criterionComparator;
    private ResourcePermissionsFactory resourcePermissionsFactory;
    private FF4j ff4j;

    @Autowired
    public CertificationCriteriaManager(CertificationCriterionDAO certificationCriterionDao,
            CertificationResultRules rules,
            CertificationCriterionComparator criterionComparator,
            ResourcePermissionsFactory resourcePermissionsFactory,
            FF4j ff4j) {
        this.certificationCriterionDao = certificationCriterionDao;
        this.rules = rules;
        this.criterionComparator = criterionComparator;
        this.resourcePermissionsFactory = resourcePermissionsFactory;
        this.ff4j = ff4j;
    }

    @Transactional
    @Cacheable(value = CacheNames.CERTIFICATION_CRITERIA)
    public List<CertificationCriterionWithAttributes> getAllWithAttributes() {
        LOGGER.debug("Getting all criterion with attributes from the database (not cached).");
        List<CertificationCriterion> allCriteria = getAll();
        List<CertificationCriterionWithAttributes> allCriteriaWithAttributes = allCriteria.stream()
                .map(criterion -> buildCertificationCriterionWithAttributes(criterion))
                .collect(Collectors.toList());
        setSortOrder(allCriteriaWithAttributes);
        return allCriteriaWithAttributes;
    }

    public List<CertificationCriterionWithAttributes> getActiveWithAttributes(String certificationEdition,
            LocalDate startDay, LocalDate endDay) {
        List<CertificationCriterionWithAttributes> activeCriteriaWithAttributes = getActive(certificationEdition, startDay, endDay).stream()
                .map(criterion -> buildCertificationCriterionWithAttributes(criterion))
                .collect(Collectors.toList());
        setSortOrder(activeCriteriaWithAttributes);
        return activeCriteriaWithAttributes;
    }

    public List<CertificationCriterion> getActive(String certificationEdition, LocalDate startDay, LocalDate endDay) {
        List<CertificationCriterion> activeCriteria = getActiveBetween(startDay, endDay);
        return activeCriteria.stream()
                .filter(criterion -> StringUtils.isEmpty(certificationEdition)
                        ? true
                        : criterion.getCertificationEdition() == null || criterion.getCertificationEdition().equals(certificationEdition))
                .collect(Collectors.toList());
    }

    public List<CertificationCriterion> getCriteriaAvailableToListingAndUser(CertifiedProductSearchDetails listing) {
        return Stream.concat(
                getAttestedCriteria(listing).stream(),
                getEditableCriteria(listing).stream())
            .distinct()
            .sorted(criterionComparator)
            .collect(Collectors.toList());
    }

    private List<CertificationCriterion> getAttestedCriteria(CertifiedProductSearchDetails listing) {
        return listing.getCertificationResults().stream()
                .filter(certResult -> certResult.getSuccess())
                .map(certResult -> certResult.getCriterion())
                .sorted(criterionComparator)
                .collect(Collectors.toList());
    }

    private List<CertificationCriterion> getEditableCriteria(CertifiedProductSearchDetails listing) {
        String edition = listing.getEdition() != null && !StringUtils.isEmpty(listing.getEdition().getName())
                        ? listing.getEdition().getName() : null;

        List<CertificationCriterion> allActiveCriteria = this.getActive(edition, listing.getCertificationDay(), LocalDate.now());
        if (!resourcePermissionsFactory.get().isUserRoleAdmin()
                && !resourcePermissionsFactory.get().isUserRoleOnc()) {
            return allActiveCriteria.stream()
                    .filter(criterion -> criterion.isEditable())
                    .sorted(criterionComparator)
                    .collect(Collectors.toList());
        }
        return allActiveCriteria;
    }

    @Transactional
    public List<CertificationCriterion> getAll() {
        return this.certificationCriterionDao.findAll().stream()
                .sorted(criterionComparator)
                .collect(Collectors.toList());
    }

    @Transactional
    public List<CertificationCriterion> getActiveBetween(LocalDate startDay, LocalDate endDay) {
        return this.certificationCriterionDao.findAll().stream()
                .filter(criterion -> DateUtil.datesOverlap(
                        Pair.of(criterion.getStartDay(), criterion.getEndDay()),
                        Pair.of(startDay, endDay)))
                .sorted(criterionComparator)
                .collect(Collectors.toList());
    }

    @Transactional
    public List<CertificationCriterion> getActiveToday() {
        LocalDate today = LocalDate.now();
        return this.certificationCriterionDao.findAll().stream()
                .filter(criterion -> DateUtil.datesOverlap(
                        Pair.of(criterion.getStartDay(), criterion.getEndDay()),
                        Pair.of(today, today)))
                .sorted(criterionComparator)
                .collect(Collectors.toList());
    }

    private CertificationCriterionWithAttributes buildCertificationCriterionWithAttributes(CertificationCriterion criterion) {
        return CertificationCriterionWithAttributes.builder()
                .id(criterion.getId())
                .certificationEdition(criterion.getCertificationEdition())
                .certificationEditionId(criterion.getCertificationEditionId())
                .description(criterion.getDescription())
                .endDay(criterion.getEndDay())
                .number(criterion.getNumber())
                .rule(criterion.getRule())
                .startDay(criterion.getStartDay())
                .title(criterion.getTitle())
                .companionGuideLink(criterion.getCompanionGuideLink())
                .attributes(AllowedAttributes.builder()
                        .additionalSoftware(rules.hasCertOption(criterion.getId(), CertificationResultRules.ADDITIONAL_SOFTWARE))
                        .apiDocumentation(rules.hasCertOption(criterion.getId(), CertificationResultRules.API_DOCUMENTATION))
                        .attestationAnswer(rules.hasCertOption(criterion.getId(), CertificationResultRules.ATTESTATION_ANSWER))
                        .conformanceMethod(rules.hasCertOption(criterion.getId(), CertificationResultRules.CONFORMANCE_METHOD))
                        .documentationUrl(rules.hasCertOption(criterion.getId(), CertificationResultRules.DOCUMENTATION_URL))
                        .exportDocumentation(rules.hasCertOption(criterion.getId(), CertificationResultRules.EXPORT_DOCUMENTATION))
                        .functionalityTested(rules.hasCertOption(criterion.getId(), CertificationResultRules.FUNCTIONALITY_TESTED))
                        .g1Success(rules.hasCertOption(criterion.getId(), CertificationResultRules.G1_SUCCESS))
                        .g2Success(rules.hasCertOption(criterion.getId(), CertificationResultRules.G2_SUCCESS))
                        .optionalStandard(rules.hasCertOption(criterion.getId(), CertificationResultRules.OPTIONAL_STANDARD))
                        .privacySecurityFramework(rules.hasCertOption(criterion.getId(), CertificationResultRules.PRIVACY_SECURITY))
                        .riskManagementSummaryInformation(ff4j.check(FeatureList.HTI_5_ERD) ? false : rules.hasCertOption(criterion.getId(), CertificationResultRules.RISK_MANAGEMENT_SUMMARY_INFORMATION))
                        .sed(rules.hasCertOption(criterion.getId(), CertificationResultRules.SED))
                        .serviceBaseUrlList(rules.hasCertOption(criterion.getId(), CertificationResultRules.SERVICE_BASE_URL_LIST))
                        .standardsTested(rules.hasCertOption(criterion.getId(), CertificationResultRules.STANDARDS_TESTED))
                        .svap(rules.hasCertOption(criterion.getId(), CertificationResultRules.SVAP))
                        .testData(rules.hasCertOption(criterion.getId(), CertificationResultRules.TEST_DATA))
                        .testProcedure(rules.hasCertOption(criterion.getId(), CertificationResultRules.TEST_PROCEDURE))
                        .testTool(rules.hasCertOption(criterion.getId(), CertificationResultRules.TEST_TOOLS_USED))
                        .useCases(rules.hasCertOption(criterion.getId(), CertificationResultRules.USE_CASES))
                        .standard(rules.hasCertOption(criterion.getId(), CertificationResultRules.STANDARD))
                        .codeSet(rules.hasCertOption(criterion.getId(), CertificationResultRules.CODE_SET))
                        .build())
                .build();
    }

    private void setSortOrder(List<CertificationCriterionWithAttributes> criteria) {
        for (int i = 0; i < criteria.size(); i++) {
            criteria.get(i).setSortOrder(i);
        }
    }
}
