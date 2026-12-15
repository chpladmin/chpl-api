package gov.healthit.chpl.search;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.Logger;
import org.ff4j.FF4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import gov.healthit.chpl.FeatureList;
import gov.healthit.chpl.compliance.directreview.DirectReviewSearchService;
import gov.healthit.chpl.domain.CertificationEdition;
import gov.healthit.chpl.domain.IdNamePair;
import gov.healthit.chpl.domain.concept.CertificationEditionConcept;
import gov.healthit.chpl.exception.InvalidArgumentsException;
import gov.healthit.chpl.exception.ValidationException;
import gov.healthit.chpl.search.domain.ComplianceSearchFilter;
import gov.healthit.chpl.search.domain.ListingSearchResponse;
import gov.healthit.chpl.search.domain.ListingSearchResult;
import gov.healthit.chpl.search.domain.ListingSearchResult.CQMSearchResult;
import gov.healthit.chpl.search.domain.ListingSearchResult.CertificationCriterionSearchResult;
import gov.healthit.chpl.search.domain.ListingSearchResult.CertificationCriterionSearchResultWithLongFields;
import gov.healthit.chpl.search.domain.NonConformitySearchOptions;
import gov.healthit.chpl.search.domain.OrderByOption;
import gov.healthit.chpl.search.domain.RiskManagementSummaryInformationlSearchOptions;
import gov.healthit.chpl.search.domain.RwtSearchOptions;
import gov.healthit.chpl.search.domain.SearchRequest;
import gov.healthit.chpl.search.domain.SearchSetOperator;
import gov.healthit.chpl.util.CertificationStatusUtil;
import lombok.NoArgsConstructor;
import lombok.Synchronized;
import lombok.extern.log4j.Log4j2;

@Component("listingSearchService")
@NoArgsConstructor
@Log4j2
public class ListingSearchService {
    private static final Integer MAX_PAGE_SIZE = 100;
    private static final String CURES_UPDATE_EDITION = "2015" + CertificationEdition.CURES_SUFFIX;
    private SearchRequestValidator searchRequestValidator;
    private SearchRequestNormalizer searchRequestNormalizer;
    private ListingSearchManager listingSearchManager;
    private DirectReviewSearchService drService;
    private DateTimeFormatter dateFormatter;
    private Set<String> activeStatuses = CertificationStatusUtil.getActiveStatusNames().stream().collect(Collectors.toSet());
    private FF4j ff4j;

    @Autowired
    public ListingSearchService(SearchRequestValidator searchRequestValidator,
            ListingSearchManager listingSearchManager,
            DirectReviewSearchService drService,
            FF4j ff4j) {
        this.searchRequestValidator = searchRequestValidator;
        this.listingSearchManager = listingSearchManager;
        this.searchRequestNormalizer = new SearchRequestNormalizer();
        this.drService = drService;
        dateFormatter = DateTimeFormatter.ofPattern(SearchRequest.CERTIFICATION_DATE_SEARCH_FORMAT);
        this.ff4j = ff4j;
    }

    public ListingSearchResult findListing(Long listingId) throws InvalidArgumentsException {
        List<ListingSearchResult> listings = listingSearchManager.getAllListings();
        Optional<ListingSearchResult> matchedListing = listings.stream()
                .filter(listing -> listing.getId().equals(listingId))
                .findAny();

        if (matchedListing.isEmpty()) {
            throw new InvalidArgumentsException("Listing with ID " + listingId + " does not exist.");
        }
        return matchedListing.get();
    }

    public List<ListingSearchResult> findActiveListingsForDeveloper(Long developerId) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .developerId(developerId)
                    .certificationStatuses(activeStatuses)
                    .pageSize(MAX_PAGE_SIZE)
                    .pageNumber(0)
                    .build();
            List<ListingSearchResult> searchResults = getAllPagesOfSearchResults(searchRequest);
            return searchResults;
        } catch (ValidationException ex) {
            LOGGER.error("Could not retrieve listings from search request.", ex);
            return null;
        }
    }

    @Synchronized
    public ListingSearchResponse findListings(SearchRequest searchRequest) throws ValidationException {
        searchRequestNormalizer.normalize(searchRequest);
        searchRequestValidator.validate(searchRequest);

        List<ListingSearchResult> listings = listingSearchManager.getAllListings();
        LOGGER.debug("Total listings: " + listings.size());
        List<ListingSearchResult> listingsMatchingSearchTermOnly = listings.stream()
                .filter(listing -> matchesSearchTerm(listing, searchRequest.getSearchTerm()))
                .collect(Collectors.toList());
        LOGGER.debug("Total listings matching search term only: " + listingsMatchingSearchTermOnly.size());
        List<ListingSearchResult> matchedListings = listingsMatchingSearchTermOnly.stream()
                .filter(listing -> matchesListingIds(listing, searchRequest.getListingIds()))
                .filter(listing -> matchesAcbNames(listing, searchRequest.getCertificationBodies()))
                .filter(listing -> matchesCertificationStatuses(listing, searchRequest.getCertificationStatuses()))
                .filter(listing -> matchesDerivedCertificationEditions(listing, searchRequest.getDerivedCertificationEditions()))
                .filter(listing -> matchesCertificationEditions(listing, searchRequest.getCertificationEditions()))
                .filter(listing -> matchesDeveloper(listing, searchRequest.getDeveloper()))
                .filter(listing -> matchesDeveloperId(listing, searchRequest.getDeveloperId()))
                .filter(listing -> matchesProduct(listing, searchRequest.getProduct()))
                .filter(listing -> matchesVersion(listing, searchRequest.getVersion()))
                .filter(listing -> matchesPracticeType(listing, searchRequest.getPracticeType()))
                .filter(listing -> matchesCriteria(listing, searchRequest.getCertificationCriteriaIds(), searchRequest.getCertificationCriteriaOperator()))
                .filter(listing -> matchesCqms(listing, searchRequest.getCqms(), searchRequest.getCqmsOperator()))
                .filter(listing -> matchesCertificationDateRange(listing, searchRequest.getCertificationDateStart(), searchRequest.getCertificationDateEnd()))
                .filter(listing -> matchesDecertificationDateRange(listing, searchRequest.getDecertificationDateStart(), searchRequest.getDecertificationDateEnd()))
                .filter(listing -> matchesComplianceFilter(listing, searchRequest.getComplianceActivity()))
                .filter(listing -> matchesRwtFilter(listing, searchRequest.getRwtOptions(), searchRequest.getRwtOperator()))
                .filter(listing -> matchesHasAnySvapFilter(listing, searchRequest.getHasAnySvap()))
                .filter(listing -> matchesSvapNoticeUrlFilter(listing, searchRequest.getHasSvapNoticeUrl()))
                .filter(listing -> matchesSvaps(listing, searchRequest.getSvapIds(), searchRequest.getSvapOperator()))
                .filter(listing -> matchesStandards(listing, searchRequest.getStandardIds(), searchRequest.getStandardOperator()))
                .filter(listing -> matchesRiskManagementSummaryInformationFilter(listing, searchRequest.getRiskManagementSummaryInformationOptions()))
                .collect(Collectors.toList());
        LOGGER.debug("Total matched listings: " + matchedListings.size());

        clearMatchedListingsIfDirectReviewsUnavailableAndComplianceFiltering(searchRequest, matchedListings);

        ListingSearchResponse response = new ListingSearchResponse();
        response.setRecordCount(matchedListings.size());
        response.setSearchTermRecordCount(!StringUtils.isEmpty(searchRequest.getSearchTerm()) ? listingsMatchingSearchTermOnly.size() : null);
        response.setPageNumber(searchRequest.getPageNumber());
        response.setPageSize(searchRequest.getPageSize());
        response.setDirectReviewsAvailable(drService.doesCacheHaveAnyOkData());

        sort(matchedListings, searchRequest.getOrderBy(), searchRequest.getSortDescending());
        List<ListingSearchResult> pageOfListings = getPage(matchedListings, getBeginIndex(searchRequest), getEndIndex(searchRequest));
        response.setResults(pageOfListings);
        return response;
    }

    private void clearMatchedListingsIfDirectReviewsUnavailableAndComplianceFiltering(
            SearchRequest searchRequest,
            List<ListingSearchResult> matchedListings) {
        if (hasAnyComplianceFilters(searchRequest.getComplianceActivity()) && !drService.doesCacheHaveAnyOkData()) {
            matchedListings.clear();
        }
    }

    private boolean hasAnyComplianceFilters(ComplianceSearchFilter complianceFilter) {
        return complianceFilter != null
                && (complianceFilter.getHasHadComplianceActivity() != null
                        || CollectionUtils.isNotEmpty(complianceFilter.getNonConformityOptions()));
    }

    public List<ListingSearchResult> getAllPagesOfSearchResults(SearchRequest searchRequest) throws ValidationException {
        List<ListingSearchResult> searchResults = new ArrayList<ListingSearchResult>();
        ListingSearchResponse searchResponse = findListings(searchRequest);
        searchResults.addAll(searchResponse.getResults());
        while (searchResponse.getRecordCount() > searchResults.size()) {
            searchRequest.setPageSize(searchResponse.getPageSize());
            searchRequest.setPageNumber(searchResponse.getPageNumber() + 1);
            searchResponse = findListings(searchRequest);
            searchResults.addAll(searchResponse.getResults());
        }
        return searchResults;
    }

    public List<ListingSearchResult> getAllPagesOfSearchResults(SearchRequest searchRequest, Logger logger) {
        List<ListingSearchResult> searchResults = new ArrayList<ListingSearchResult>();
        try {
            logger.debug(searchRequest.toString());
            ListingSearchResponse searchResponse = findListings(searchRequest);
            searchResults.addAll(searchResponse.getResults());
            while (searchResponse.getRecordCount() > searchResults.size()) {
                searchRequest.setPageSize(searchResponse.getPageSize());
                searchRequest.setPageNumber(searchResponse.getPageNumber() + 1);
                logger.debug(searchRequest.toString());
                searchResponse = findListings(searchRequest);
                searchResults.addAll(searchResponse.getResults());
            }
            logger.debug("Found {} total listings for search request {}.", searchResults.size(), searchRequest);
        } catch (ValidationException ex) {
            logger.error("Could not retrieve listings from search request.", ex);
        }
        return searchResults;
    }

    private boolean matchesSearchTerm(ListingSearchResult listing, String searchTerm) {
        if (StringUtils.isEmpty(searchTerm)) {
            return true;
        }

        String searchTermUpperCase = searchTerm.toUpperCase();
        return (listing.getDeveloper() != null && !StringUtils.isEmpty(listing.getDeveloper().getName()) && listing.getDeveloper().getName().toUpperCase().contains(searchTermUpperCase))
                || (listing.getProduct() != null && !StringUtils.isEmpty(listing.getProduct().getName()) && listing.getProduct().getName().toUpperCase().contains(searchTermUpperCase))
                || (!CollectionUtils.isEmpty(listing.getPreviousDevelopers()) && doProductOwnersMatchSearchTerm(listing.getPreviousDevelopers(), searchTermUpperCase))
                || (!CollectionUtils.isEmpty(listing.getPreviousChplProductNumbers()) && doPreviousChplProductNumbersMatchSearchTerm(listing.getPreviousChplProductNumbers(), searchTermUpperCase))
                || (!StringUtils.isEmpty(listing.getChplProductNumber()) && listing.getChplProductNumber().toUpperCase().contains(searchTermUpperCase))
                || (!StringUtils.isEmpty(listing.getAcbCertificationId()) && listing.getAcbCertificationId().toUpperCase().contains(searchTermUpperCase));
    }

    private boolean doProductOwnersMatchSearchTerm(Set<IdNamePair> productOwners, String searchTerm) {
        Set<String> uppercaseNames = productOwners.stream()
                .filter(productOwner -> !StringUtils.isEmpty(productOwner.getName()))
                .map(productOwner -> productOwner.getName().toUpperCase())
                .collect(Collectors.toSet());
        return uppercaseNames.stream()
                .filter(productOwnerName -> productOwnerName.contains(searchTerm))
                .findAny().isPresent();
    }

    private boolean doPreviousChplProductNumbersMatchSearchTerm(Set<String> previousChplProductNumbers, String searchTerm) {
        Set<String> uppercaseChplProductNumbers = previousChplProductNumbers.stream()
                .filter(chplProductNumber -> !StringUtils.isEmpty(chplProductNumber))
                .map(chplProductNumber -> chplProductNumber.toUpperCase())
                .collect(Collectors.toSet());
        return uppercaseChplProductNumbers.stream()
                .filter(chplProductNumber -> chplProductNumber.contains(searchTerm))
                .findAny().isPresent();
    }

    private boolean matchesListingIds(ListingSearchResult listing, Set<Long> listingIds) {
        if (CollectionUtils.isEmpty(listingIds)) {
            return true;
        }

        return listingIds.stream()
                .anyMatch(listingId -> listingId.equals(listing.getId()));
    }

    private boolean matchesAcbNames(ListingSearchResult listing, Set<String> acbNames) {
        if (CollectionUtils.isEmpty(acbNames)) {
            return true;
        }

        List<String> acbNamesUpperCase = acbNames.stream().map(acbName -> acbName.toUpperCase()).collect(Collectors.toList());
        return listing.getCertificationBody() != null
                && !StringUtils.isEmpty(listing.getCertificationBody().getName())
                && acbNamesUpperCase.contains(listing.getCertificationBody().getName().toUpperCase());
    }

    private boolean matchesCertificationStatuses(ListingSearchResult listing, Set<String> certificationStatuses) {
        if (CollectionUtils.isEmpty(certificationStatuses)) {
            return true;
        }

        List<String> certificationStatusesUpperCase = certificationStatuses.stream().map(certStatus -> certStatus.toUpperCase()).collect(Collectors.toList());
        return listing.getCertificationStatus() != null
                && !StringUtils.isEmpty(listing.getCertificationStatus().getName())
                && certificationStatusesUpperCase.contains(listing.getCertificationStatus().getName().toUpperCase());
    }

    private boolean matchesCertificationEditions(ListingSearchResult listing, Set<String> certificationEditions) {
        if (CollectionUtils.isEmpty(certificationEditions)) {
            return true;
        }

        return listing.getEdition() != null
                && !StringUtils.isEmpty(listing.getEdition().getName())
                && certificationEditions.contains(listing.getEdition().getName());
    }

    private boolean matchesDerivedCertificationEditions(ListingSearchResult listing, Set<String> derivedCertificationEditions) {
        if (CollectionUtils.isEmpty(derivedCertificationEditions)) {
            return true;
        }

        return derivedCertificationEditions.stream()
                .anyMatch(edition -> matchesDerivedCertificationEdition(listing, edition));
    }

    private boolean matchesDerivedCertificationEdition(ListingSearchResult listing, String derivedCertificationEdition) {
        boolean editionMatch = false;
        if (derivedCertificationEdition.equalsIgnoreCase(CURES_UPDATE_EDITION)) {
            editionMatch = listing.getEdition() != null
                    && !StringUtils.isEmpty(listing.getEdition().getName())
                    && listing.getEdition().getName().equals(CertificationEditionConcept.CERTIFICATION_EDITION_2015.getYear())
                    && BooleanUtils.isTrue(listing.getCuresUpdate());
        } else if (derivedCertificationEdition.equals(CertificationEditionConcept.CERTIFICATION_EDITION_2015.getYear())) {
            editionMatch = listing.getEdition() != null
                    && !StringUtils.isEmpty(listing.getEdition().getName())
                    && listing.getEdition().getName().equals(CertificationEditionConcept.CERTIFICATION_EDITION_2015.getYear())
                    && BooleanUtils.isFalse(listing.getCuresUpdate());
        } else {
            editionMatch = listing.getEdition() != null
                    && !StringUtils.isEmpty(listing.getEdition().getName())
                    && derivedCertificationEdition.equals(listing.getEdition().getName());
        }
        return editionMatch;
    }

    private boolean matchesDeveloper(ListingSearchResult listing, String developer) {
        if (StringUtils.isEmpty(developer)) {
            return true;
        }

        return listing.getDeveloper() != null
                && !StringUtils.isEmpty(listing.getDeveloper().getName())
                && listing.getDeveloper().getName().toUpperCase().contains(developer.toUpperCase());
    }

    private boolean matchesDeveloperId(ListingSearchResult listing, Long developerId) {
        if (developerId == null) {
            return true;
        }

        return listing.getDeveloper() != null
                && listing.getDeveloper().getId() != null
                && listing.getDeveloper().getId().equals(developerId);
    }

    private boolean matchesProduct(ListingSearchResult listing, String product) {
        if (StringUtils.isEmpty(product)) {
            return true;
        }

        return listing.getProduct() != null
                && !StringUtils.isEmpty(listing.getProduct().getName())
                && listing.getProduct().getName().toUpperCase().contains(product.toUpperCase());
    }

    private boolean matchesVersion(ListingSearchResult listing, String version) {
        if (StringUtils.isEmpty(version)) {
            return true;
        }

        return listing.getVersion() != null
                && !StringUtils.isEmpty(listing.getVersion().getName())
                && listing.getVersion().getName().toUpperCase().contains(version.toUpperCase());
    }

    private boolean matchesPracticeType(ListingSearchResult listing, String practiceType) {
        if (StringUtils.isEmpty(practiceType)) {
            return true;
        }

        return listing.getPracticeType() != null
                && !StringUtils.isEmpty(listing.getPracticeType().getName())
                && listing.getPracticeType().getName().toUpperCase().contains(practiceType.toUpperCase());
    }

    private boolean matchesCriteria(ListingSearchResult listing, Set<Long> criteriaIds, SearchSetOperator searchOperator) {
        if (CollectionUtils.isEmpty(criteriaIds)) {
            return true;
        }
        if (searchOperator.equals(SearchSetOperator.AND)) {
            return criteriaIds.stream()
                    .allMatch(criterionId -> getCriteriaIds(listing.getCriteriaMet()).contains(criterionId));
        } else if (searchOperator.equals(SearchSetOperator.OR)) {
            return criteriaIds.stream()
                    .anyMatch(criterionId -> getCriteriaIds(listing.getCriteriaMet()).contains(criterionId));
        }
        return false;
    }

    private Set<Long> getCriteriaIds(Set<CertificationCriterionSearchResult> criteria) {
        return criteria.stream()
                .map(criterion -> criterion.getId())
                .collect(Collectors.toSet());
    }

    private boolean matchesCqms(ListingSearchResult listing, Set<String> cqmNumbers, SearchSetOperator searchOperator) {
        if (CollectionUtils.isEmpty(cqmNumbers)) {
            return true;
        }
        if (searchOperator.equals(SearchSetOperator.AND)) {
            return cqmNumbers.stream()
                    .allMatch(cqmNumber -> getCqmNumbers(listing.getCqmsMet()).contains(cqmNumber));
        } else if (searchOperator.equals(SearchSetOperator.OR)) {
            return cqmNumbers.stream()
                    .anyMatch(cqmNumber -> getCqmNumbers(listing.getCqmsMet()).contains(cqmNumber));
        }
        return false;
    }

    private Set<String> getCqmNumbers(Set<CQMSearchResult> cqms) {
        return cqms.stream()
                .map(cqm -> cqm.getNumber())
                .collect(Collectors.toSet());
    }

    private boolean matchesComplianceFilter(ListingSearchResult listing, ComplianceSearchFilter complianceFilter) {
        if (complianceFilter == null
                || (complianceFilter.getHasHadComplianceActivity() == null
                        && CollectionUtils.isEmpty(complianceFilter.getNonConformityOptions()))) {
            return true;
        }

        boolean matchesHasHadComplianceActivityFilter = matchesHasHadComplianceFilter(listing, complianceFilter.getHasHadComplianceActivity());

        Boolean matchesNeverNonConformityFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.NEVER_NONCONFORMITY)) {
            matchesNeverNonConformityFilter = listing.getOpenSurveillanceNonConformityCount() == 0
                    && listing.getClosedSurveillanceNonConformityCount() == 0
                    && listing.getOpenDirectReviewNonConformityCount() == 0
                    && listing.getClosedDirectReviewNonConformityCount() == 0;
        }
        Boolean matchesOpenNonConformityFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.OPEN_NONCONFORMITY)) {
            matchesOpenNonConformityFilter = listing.getOpenDirectReviewNonConformityCount() > 0
                    || listing.getOpenSurveillanceNonConformityCount() > 0;
        }
        Boolean matchesClosedNonConformityFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.CLOSED_NONCONFORMITY)) {
            matchesClosedNonConformityFilter = listing.getClosedDirectReviewNonConformityCount() > 0
                    || listing.getClosedSurveillanceNonConformityCount() > 0;
        }
        Boolean matchesNotNeverNonConformityFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.NOT_NEVER_NONCONFORMITY)) {
            matchesNotNeverNonConformityFilter = listing.getOpenSurveillanceNonConformityCount() > 0
                    || listing.getClosedSurveillanceNonConformityCount() > 0
                    || listing.getOpenDirectReviewNonConformityCount() > 0
                    || listing.getClosedDirectReviewNonConformityCount() > 0;
        }
        Boolean matchesNotOpenNonConformityFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.NOT_OPEN_NONCONFORMITY)) {
            matchesNotOpenNonConformityFilter = listing.getOpenDirectReviewNonConformityCount() == 0
                    && listing.getOpenSurveillanceNonConformityCount() == 0;
        }
        Boolean matchesNotClosedNonConformityFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.NOT_CLOSED_NONCONFORMITY)) {
            matchesNotClosedNonConformityFilter = listing.getClosedDirectReviewNonConformityCount() == 0
                    && listing.getClosedSurveillanceNonConformityCount() == 0;
        }
        Boolean matchesClosedCapFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.CLOSED_CAP)) {
            matchesClosedCapFilter = listing.getClosedCapCount() > 0;
        }
        Boolean matchesOpenCapFilter = null;
        if (complianceFilter.getNonConformityOptions().contains(NonConformitySearchOptions.OPEN_CAP)) {
            matchesOpenCapFilter = listing.getOpenCapCount() > 0;
        }

        if (ObjectUtils.anyNotNull(matchesNeverNonConformityFilter, matchesOpenNonConformityFilter, matchesClosedNonConformityFilter,
                matchesNotNeverNonConformityFilter, matchesNotOpenNonConformityFilter, matchesNotClosedNonConformityFilter,
                matchesClosedCapFilter, matchesOpenCapFilter)) {
            boolean matchesNonConformityFilter = applyOperation(complianceFilter.getNonConformityOptionsOperator(),
                    matchesNeverNonConformityFilter, matchesOpenNonConformityFilter, matchesClosedNonConformityFilter,
                    matchesNotNeverNonConformityFilter, matchesNotOpenNonConformityFilter, matchesNotClosedNonConformityFilter,
                    matchesClosedCapFilter, matchesOpenCapFilter);
            return matchesHasHadComplianceActivityFilter && matchesNonConformityFilter;
        }
        return matchesHasHadComplianceActivityFilter;
    }

    private boolean matchesHasHadComplianceFilter(ListingSearchResult listing, Boolean hasHadComplianceFilter) {
        if (hasHadComplianceFilter == null) {
            return true;
        }
        if (hasHadComplianceFilter) {
            return listing.getSurveillanceCount() > 0 || listing.getDirectReviewCount() > 0;
        } else {
            return listing.getSurveillanceCount() == 0 && listing.getDirectReviewCount() == 0;
        }
    }

    private boolean matchesRwtFilter(ListingSearchResult listing, Set<RwtSearchOptions> rwtOptions, SearchSetOperator rwtOperator) {
        if (CollectionUtils.isEmpty(rwtOptions)) {
            return true;
        }

        Boolean matchesHasPlansFilter = null;
        if (rwtOptions.contains(RwtSearchOptions.HAS_PLANS_URL)) {
            matchesHasPlansFilter = StringUtils.isNotBlank(listing.getRwtPlansUrl());
        }
        Boolean matchesNoPlansFilter = null;
        if (rwtOptions.contains(RwtSearchOptions.NO_PLANS_URL)) {
            matchesNoPlansFilter = StringUtils.isBlank(listing.getRwtPlansUrl());
        }
        Boolean matchesResultsFilter = null;
        if (rwtOptions.contains(RwtSearchOptions.HAS_RESULTS_URL)) {
            matchesResultsFilter = StringUtils.isNotBlank(listing.getRwtResultsUrl());
        }
        Boolean matchesNoResultsFilter = null;
        if (rwtOptions.contains(RwtSearchOptions.NO_RESULTS_URL)) {
            matchesNoResultsFilter = StringUtils.isBlank(listing.getRwtResultsUrl());
        }

        boolean matchesRwtFilter = applyOperation(rwtOperator,
                matchesHasPlansFilter, matchesNoPlansFilter, matchesResultsFilter,
                matchesNoResultsFilter);
        return matchesRwtFilter;
    }

    private boolean matchesRiskManagementSummaryInformationFilter(ListingSearchResult listing,
            Set<RiskManagementSummaryInformationlSearchOptions> riskManagementSummaryInformationOptions) {

        if (ff4j.check(FeatureList.HTI_5_ERD) || CollectionUtils.isEmpty(riskManagementSummaryInformationOptions)) {
            return true;
        }

        String riskManagementSummaryInformation = listing.getRiskManagementSummaryInformation() != null ? listing.getRiskManagementSummaryInformation().getValue() : "";

        if (riskManagementSummaryInformationOptions.contains(RiskManagementSummaryInformationlSearchOptions.HAS_RISK_MANAGEMENT_SUMMARY_INFORMATION)) {
            return StringUtils.isNotBlank(riskManagementSummaryInformation);
        }
        if (riskManagementSummaryInformationOptions.contains(RiskManagementSummaryInformationlSearchOptions.NO_RISK_MANAGEMENT_SUMMARY_INFORMATION)) {
            return StringUtils.isBlank(riskManagementSummaryInformation);
        }

        return true;
    }

    private boolean matchesHasAnySvapFilter(ListingSearchResult listing, Boolean hasAnySvapFilter) {
        if (hasAnySvapFilter == null) {
            return true;
        }
        boolean listingHasAnySvapData = !StringUtils.isEmpty(listing.getSvapNoticeUrl())
                || !CollectionUtils.isEmpty(listing.getSvaps());

        if ((BooleanUtils.isTrue(hasAnySvapFilter) && listingHasAnySvapData)
                || (BooleanUtils.isFalse(hasAnySvapFilter) && !listingHasAnySvapData)) {
            return true;
        }
        return false;
    }

    private boolean matchesSvapNoticeUrlFilter(ListingSearchResult listing, Boolean hasSvapNoticeUrlFilter) {
        if (hasSvapNoticeUrlFilter == null) {
            return true;
        }
        if ((BooleanUtils.isTrue(hasSvapNoticeUrlFilter) && !StringUtils.isEmpty(listing.getSvapNoticeUrl()))
                || (BooleanUtils.isFalse(hasSvapNoticeUrlFilter) && StringUtils.isEmpty(listing.getSvapNoticeUrl()))) {
            return true;
        }
        return false;
    }

    private boolean matchesSvaps(ListingSearchResult listing, Set<Long> svapIds, SearchSetOperator searchOperator) {
        if (CollectionUtils.isEmpty(svapIds)) {
            return true;
        }
        if (searchOperator.equals(SearchSetOperator.AND)) {
            return svapIds.stream()
                    .allMatch(svapId -> getSvapIds(listing.getSvaps()).contains(svapId));
        } else if (searchOperator.equals(SearchSetOperator.OR)) {
            return svapIds.stream()
                    .anyMatch(svapId -> getSvapIds(listing.getSvaps()).contains(svapId));
        }
        return false;
    }

    private Set<Long> getSvapIds(Set<CertificationCriterionSearchResultWithLongFields> certResultWithSvapIds) {
        return certResultWithSvapIds.stream()
                .flatMap(result -> result.getValues().stream())
                .collect(Collectors.toSet());
    }

    private boolean matchesStandards(ListingSearchResult listing, Set<Long> standardIds, SearchSetOperator searchOperator) {
        if (CollectionUtils.isEmpty(standardIds)) {
            return true;
        }
        if (searchOperator.equals(SearchSetOperator.AND)) {
            return standardIds.stream()
                    .allMatch(standardId -> listing.getStandardsMet().contains(standardId));
        } else if (searchOperator.equals(SearchSetOperator.OR)) {
            return standardIds.stream()
                    .anyMatch(standardId -> listing.getStandardsMet().contains(standardId));
        }
        return false;
    }

    private boolean applyOperation(SearchSetOperator operation, Boolean... filters) {
        List<Boolean> nonNullFilters = Stream.of(filters)
                .filter(booleanElement -> booleanElement != null)
                .collect(Collectors.toList());
        if (CollectionUtils.isEmpty(nonNullFilters)) {
            return false;
        }

        if (operation == null || operation.equals(SearchSetOperator.AND)) {
            return BooleanUtils.and(nonNullFilters.toArray(new Boolean[nonNullFilters.size()]));
        } else if (operation.equals(SearchSetOperator.OR)) {
            return BooleanUtils.or(nonNullFilters.toArray(new Boolean[nonNullFilters.size()]));
        } else {
            LOGGER.error("Unknown operation: " + operation);
        }
        return false;
    }

    private boolean matchesCertificationDateRange(ListingSearchResult listing, String certificationDateRangeStart,
            String certificationDateRangeEnd) {
        if (StringUtils.isAllEmpty(certificationDateRangeStart, certificationDateRangeEnd)) {
            return true;
        }
        LocalDate startDate = parseLocalDate(certificationDateRangeStart);
        LocalDate endDate = parseLocalDate(certificationDateRangeEnd);
        if (listing.getCertificationDate() != null) {
            if (startDate == null && endDate != null) {
                return listing.getCertificationDate().isEqual(endDate) || listing.getCertificationDate().isBefore(endDate);
            } else if (startDate != null && endDate == null) {
                return listing.getCertificationDate().isEqual(startDate) || listing.getCertificationDate().isAfter(startDate);
            } else {
                return (listing.getCertificationDate().isEqual(endDate) || listing.getCertificationDate().isBefore(endDate))
                        && (listing.getCertificationDate().isEqual(startDate) || listing.getCertificationDate().isAfter(startDate));
            }
        }
        return false;
    }

    private boolean matchesDecertificationDateRange(ListingSearchResult listing, String decertificationDateRangeStart,
            String decertificationDateRangeEnd) {
        if (StringUtils.isAllEmpty(decertificationDateRangeStart, decertificationDateRangeEnd)) {
            return true;
        }
        LocalDate startDate = parseLocalDate(decertificationDateRangeStart);
        LocalDate endDate = parseLocalDate(decertificationDateRangeEnd);
        if (listing.getDecertificationDate() != null) {
            if (startDate == null && endDate != null) {
                return listing.getDecertificationDate().isEqual(endDate) || listing.getDecertificationDate().isBefore(endDate);
            } else if (startDate != null && endDate == null) {
                return listing.getDecertificationDate().isEqual(startDate) || listing.getDecertificationDate().isAfter(startDate);
            } else {
                return listing.getDecertificationDate().isEqual(startDate) || listing.getDecertificationDate().isEqual(endDate)
                        || (listing.getDecertificationDate().isBefore(endDate) && listing.getDecertificationDate().isAfter(startDate));
            }
        }
        return false;
    }

    private LocalDate parseLocalDate(String dateString) {
        if (StringUtils.isEmpty(dateString)) {
            return null;
        }

        LocalDate date = null;
        try {
            date = LocalDate.parse(dateString, dateFormatter);
        } catch (DateTimeParseException ex) {
            LOGGER.error("Cannot parse " + dateString + " as date of the format " + SearchRequest.CERTIFICATION_DATE_SEARCH_FORMAT);
        }
        return date;
    }

    private List<ListingSearchResult> getPage(List<ListingSearchResult> listings, int beginIndex, int endIndex) {
        if (endIndex > listings.size()) {
            endIndex = listings.size();
        }
        if (endIndex <= beginIndex) {
            return new ArrayList<ListingSearchResult>();
        }
        LOGGER.debug("Getting filtered listing results between [" + beginIndex + ", " + endIndex + ")");
        return listings.subList(beginIndex, endIndex);
    }

    private int getBeginIndex(SearchRequest searchRequest) {
        return searchRequest.getPageNumber() * searchRequest.getPageSize();
    }

    private int getEndIndex(SearchRequest searchRequest) {
        return getBeginIndex(searchRequest) + searchRequest.getPageSize();
    }

    private void sort(List<ListingSearchResult> listings, OrderByOption orderBy, boolean descending) {
        if (orderBy == null) {
            return;
        }

        switch (orderBy) {
        case DERIVED_EDITION:
            listings.sort(new DerivedEditionComparator(descending));
            break;
        case EDITION:
            listings.sort(new EditionComparator(descending));
            break;
        case DEVELOPER:
            listings.sort(new DeveloperComparator(descending));
            break;
        case PRODUCT:
            listings.sort(new ProductComparator(descending));
            break;
        case VERSION:
            listings.sort(new VersionComparator(descending));
            break;
        case CERTIFICATION_DATE:
            listings.sort(new CertificationDateComparator(descending));
            break;
        case CHPL_ID:
            listings.sort(new ChplIdComparator(descending));
            break;
        case STATUS:
            listings.sort(new CertificationStatusComparator(descending));
            break;
        case OPEN_SURVEILLANCE_NC_COUNT:
            listings.sort(new OpenSurveillanceNonConformityComparator(descending));
            break;
        case CLOSED_SURVEILLANCE_NC_COUNT:
            listings.sort(new ClosedSurveillanceNonConformityComparator(descending));
            break;
        case OPEN_DIRECT_REVIEW_NC_COUNT:
            listings.sort(new OpenDirectReviewNonConformityComparator(descending));
            break;
        case CLOSED_DIRECT_REVIEW_NC_COUNT:
            listings.sort(new ClosedDirectReviewNonConformityComparator(descending));
            break;
        default:
            LOGGER.error("Unrecognized value for Order By: " + orderBy.name());
            break;
        }
    }

    private class DerivedEditionComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        DerivedEditionComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (ObjectUtils.anyNull(listing1.getEdition(), listing2.getEdition())
                    || StringUtils.isAnyEmpty(listing1.getEdition().getName(), listing2.getEdition().getName())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getDerivedEdition().compareToIgnoreCase(listing2.getDerivedEdition())) * sortFactor;
        }
    }

    private class EditionComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        EditionComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (ObjectUtils.anyNull(listing1.getEdition(), listing2.getEdition())
                    || StringUtils.isAnyEmpty(listing1.getEdition().getName(), listing2.getEdition().getName())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getEdition().getName().compareToIgnoreCase(listing2.getEdition().getName())) * sortFactor;
        }
    }

    private class DeveloperComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        DeveloperComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (ObjectUtils.anyNull(listing1.getDeveloper(), listing2.getDeveloper())
                    || StringUtils.isAnyEmpty(listing1.getDeveloper().getName(), listing2.getDeveloper().getName())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getDeveloper().getName().compareToIgnoreCase(listing2.getDeveloper().getName())) * sortFactor;
        }
    }

    private class ProductComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        ProductComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (ObjectUtils.anyNull(listing1.getProduct(), listing2.getProduct())
                    || StringUtils.isAnyEmpty(listing1.getProduct().getName(), listing2.getProduct().getName())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getProduct().getName().compareToIgnoreCase(listing2.getProduct().getName())) * sortFactor;
        }
    }

    private class VersionComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        VersionComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (ObjectUtils.anyNull(listing1.getVersion(), listing2.getVersion())
                    || StringUtils.isAnyEmpty(listing1.getVersion().getName(), listing2.getVersion().getName())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getVersion().getName().compareToIgnoreCase(listing2.getVersion().getName())) * sortFactor;
        }
    }

    private class CertificationDateComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        CertificationDateComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (listing1.getCertificationDate() == null || listing2.getCertificationDate() == null) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getCertificationDate().compareTo(listing2.getCertificationDate())) * sortFactor;
        }
    }

    private class ChplIdComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        ChplIdComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (StringUtils.isAnyEmpty(listing1.getChplProductNumber(), listing2.getChplProductNumber())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getChplProductNumber().compareToIgnoreCase(listing2.getChplProductNumber())) * sortFactor;
        }
    }

    private class CertificationStatusComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        CertificationStatusComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (ObjectUtils.anyNull(listing1.getCertificationStatus(), listing2.getCertificationStatus())
                    || StringUtils.isAnyEmpty(listing1.getCertificationStatus().getName(), listing2.getCertificationStatus().getName())) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getCertificationStatus().getName().compareToIgnoreCase(listing2.getCertificationStatus().getName())) * sortFactor;
        }
    }

    private class OpenSurveillanceNonConformityComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        OpenSurveillanceNonConformityComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (listing1.getOpenSurveillanceNonConformityCount() == null || listing2.getOpenSurveillanceNonConformityCount() == null) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getOpenSurveillanceNonConformityCount().compareTo(listing2.getOpenSurveillanceNonConformityCount())) * sortFactor;
        }
    }

    private class ClosedSurveillanceNonConformityComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        ClosedSurveillanceNonConformityComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (listing1.getClosedSurveillanceNonConformityCount() == null || listing2.getClosedSurveillanceNonConformityCount() == null) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getClosedSurveillanceNonConformityCount().compareTo(listing2.getClosedSurveillanceNonConformityCount())) * sortFactor;
        }
    }

    private class OpenDirectReviewNonConformityComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        OpenDirectReviewNonConformityComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (listing1.getOpenDirectReviewNonConformityCount() == null || listing2.getOpenDirectReviewNonConformityCount() == null) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getOpenDirectReviewNonConformityCount().compareTo(listing2.getOpenDirectReviewNonConformityCount())) * sortFactor;
        }
    }

    private class ClosedDirectReviewNonConformityComparator implements Comparator<ListingSearchResult> {
        private boolean descending = false;

        ClosedDirectReviewNonConformityComparator(boolean descending) {
            this.descending = descending;
        }

        @Override
        public int compare(ListingSearchResult listing1, ListingSearchResult listing2) {
            if (listing1.getClosedDirectReviewNonConformityCount() == null || listing2.getClosedDirectReviewNonConformityCount() == null) {
                return 0;
            }
            int sortFactor = descending ? -1 : 1;
            return (listing1.getClosedDirectReviewNonConformityCount().compareTo(listing2.getClosedDirectReviewNonConformityCount())) * sortFactor;
        }
    }
}
