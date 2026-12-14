package gov.healthit.chpl.changerequest.dao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import gov.healthit.chpl.changerequest.domain.ChangeRequestConverter;
import gov.healthit.chpl.changerequest.domain.ChangeRequestListingUrl;
import gov.healthit.chpl.changerequest.entity.ChangeRequestEntity;
import gov.healthit.chpl.changerequest.entity.ChangeRequestListingUrlEntity;
import gov.healthit.chpl.dao.impl.BaseDAOImpl;
import gov.healthit.chpl.exception.EntityRetrievalException;
import gov.healthit.chpl.scheduler.job.report.changeRequest.ListingChangeRequestStatus;

@Repository
public class ChangeRequestListingUrlDAO extends BaseDAOImpl {
    private ChangeRequestConverter changeRequestConverter;

    @Autowired
    public ChangeRequestListingUrlDAO(ChangeRequestConverter changeRequestConverter) {
        this.changeRequestConverter = changeRequestConverter;
    }

    public Long create(Long changeRequestId, ChangeRequestListingUrl crListingUrl) throws EntityRetrievalException {
        ChangeRequestListingUrlEntity entity = getNewEntity(changeRequestId, crListingUrl);
        create(entity);
        return entity.getId();
    }

    public ChangeRequestListingUrl getByChangeRequestId(Long changeRequestId) throws EntityRetrievalException {
        return changeRequestConverter.convert(getEntityByChangeRequestId(changeRequestId));
    }

    public Long getCountOfListingsWithNoChangeRequestsBetweenDates(List<Long> listingIds, String changeRequestTypeName,
            LocalDateTime start, LocalDateTime end) {
        String hql = "SELECT COUNT(listing.id) "
                + "FROM CertifiedProductEntity listing "
                + "WHERE listing.id IN (:listingIds) "
                + "AND NOT EXISTS ("
                + "    SELECT 1 "
                + "    FROM ChangeRequestListingUrlEntity crListingUrl "
                + "    JOIN crListingUrl.changeRequest cr "
                + "    JOIN cr.changeRequestType crType "
                + "    WHERE crListingUrl.listingId = listing.id "
                + "    AND crType.name = :changeRequestTypeName "
                + "    AND crListingUrl.deleted = false "
                + "    AND cr.deleted = false "
                + "    AND cr.creationDate >= :start "
                + "    AND cr.creationDate <= :end"
                + ")";

        Long result = entityManager
                .createQuery(hql, Long.class)
                .setParameter("listingIds", listingIds)
                .setParameter("changeRequestTypeName", changeRequestTypeName)
                .setParameter("start", start)
                .setParameter("end", end)
                .getSingleResult();

        return result;
    }

    public List<ListingChangeRequestStatus> getListingsWithNoChangeRequestsBetweenDates(List<Long> listingIds, String changeRequestTypeName,
            LocalDateTime start, LocalDateTime end) {
        String hql = "SELECT listing.id, listing.certificationBodyId "
                + "FROM CertifiedProductEntity listing "
                + "WHERE listing.id IN (:listingIds) "
                + "AND NOT EXISTS ("
                + "    SELECT 1 "
                + "    FROM ChangeRequestListingUrlEntity crListingUrl "
                + "    JOIN crListingUrl.changeRequest cr "
                + "    JOIN cr.changeRequestType crType "
                + "    WHERE crListingUrl.listingId = listing.id "
                + "    AND crType.name = :changeRequestTypeName "
                + "    AND crListingUrl.deleted = false "
                + "    AND cr.deleted = false "
                + "    AND cr.creationDate >= :start "
                + "    AND cr.creationDate <= :end"
                + ")";

        List<Object[]> entities = entityManager
                .createQuery(hql, Object[].class)
                .setParameter("listingIds", listingIds)
                .setParameter("changeRequestTypeName", changeRequestTypeName)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();

        return entities.stream()
                .map(entity -> {
                    return ListingChangeRequestStatus.builder()
                        .listingId((Long) entity[0])
                        .acbIds(Stream.of((Long) entity[1]).toList())
                        .build();
                })
                .collect(Collectors.toList());
    }

    public List<ListingChangeRequestStatus> getChangeRequestListingsOfTypeBetweenDates(String changeRequestTypeName,
            LocalDateTime start, LocalDateTime end) {
        String hql = "SELECT crListingUrl, cr "
                + "FROM ChangeRequestListingUrlEntity crListingUrl "
                + "LEFT JOIN FETCH crListingUrl.changeRequest cr "
                + "LEFT JOIN FETCH cr.changeRequestType crType "
                + "LEFT JOIN FETCH cr.certificationBodies crAcbs "
                + "LEFT JOIN FETCH cr.statuses crStatuses "
                + "LEFT JOIN FETCH crStatuses.changeRequestStatusType "
                + "WHERE crType.name = :changeRequestTypeName "
                + "AND crListingUrl.deleted = false "
                + "AND cr.deleted = false "
                + "AND crStatuses.deleted = false "
                + "AND cr.creationDate >= :start "
                + "AND cr.creationDate <= :end";

        System.out.println("Looking for listing URL change requests of type " + changeRequestTypeName + " between " + start + " and " + end);
        List<Object[]> entities = entityManager
                .createQuery(hql, Object[].class)
                .setParameter("changeRequestTypeName", changeRequestTypeName)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();
        System.out.println("Found " + entities.size() + " matching change requests");
        return entities.stream()
            .map(entity -> {
                return ListingChangeRequestStatus.builder()
                    .listingId(((ChangeRequestListingUrlEntity) entity[0]).getListingId())
                    .acbIds(((ChangeRequestEntity) entity[1]).getCertificationBodies().stream().map(acb -> acb.getId()).toList())
                    .changeRequestStatus(((ChangeRequestEntity) entity[1]).getLatestStatus().toDomain())
                    .build();
            })
            .collect(Collectors.toList());
    }

    public void update(ChangeRequestListingUrl crListingUpdate) throws EntityRetrievalException {
        ChangeRequestListingUrlEntity entity = getEntity(crListingUpdate.getId());
        entity.setUrl(crListingUpdate.getUrl());
        entity.setListingId(crListingUpdate.getListing().getId());
        entity.setCheckDate(crListingUpdate.getCheckDate());
        update(entity);
    }

    private ChangeRequestListingUrlEntity getNewEntity(Long changeRequestId, ChangeRequestListingUrl crListingUpdate) {
        ChangeRequestListingUrlEntity entity = new ChangeRequestListingUrlEntity();
        entity.setChangeRequest(getSession().find(ChangeRequestEntity.class, changeRequestId));
        entity.setUrl(crListingUpdate.getUrl());
        entity.setCheckDate(crListingUpdate.getCheckDate());
        entity.setListingId(crListingUpdate.getListing().getId());
        return entity;
    }

    private ChangeRequestListingUrlEntity getEntity(Long changeRequestListingUrlId) throws EntityRetrievalException {
        String hql = "FROM ChangeRequestListingUrlEntity crListingUrl "
                + "JOIN FETCH crListingUrl.changeRequest "
                + "WHERE (NOT crListingUrl.deleted = true) "
                + "AND (crListingUrl.id = :crListingUrlId) ";

        List<ChangeRequestListingUrlEntity> result = entityManager
                .createQuery(hql, ChangeRequestListingUrlEntity.class)
                .setParameter("crListingUrlId", changeRequestListingUrlId)
                .getResultList();

        if (result == null || result.size() == 0) {
            throw new EntityRetrievalException(
                    "Data error. Change request listing url not found in database.");
        } else if (result.size() > 1) {
            throw new EntityRetrievalException(
                    "Data error. Duplicate change request lsiting url in database.");
        }

        if (result.size() == 0) {
            return null;
        }
        return result.get(0);
    }

    private ChangeRequestListingUrlEntity getEntityByChangeRequestId(Long changeRequestId)
            throws EntityRetrievalException {
        String hql = "FROM ChangeRequestListingUrlEntity crListingUrl "
                + "JOIN FETCH crListingUrl.changeRequest "
                + "WHERE (NOT crListingUrl.deleted = true) "
                + "AND (crListingUrl.changeRequest.id = :changeRequestId) ";

        List<ChangeRequestListingUrlEntity> result = entityManager
                .createQuery(hql, ChangeRequestListingUrlEntity.class)
                .setParameter("changeRequestId", changeRequestId)
                .getResultList();

        if (result.size() == 0) {
            return null;
        }
        return result.get(0);
    }
}
