package gov.healthit.chpl.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import gov.healthit.chpl.api.deprecatedUsage.DeprecatedResponseField;
import gov.healthit.chpl.domain.CertificationResult;
import gov.healthit.chpl.entity.listing.CertificationResultEntity;
import gov.healthit.chpl.functionalitytested.CertificationResultFunctionalityTested;
import gov.healthit.chpl.sed.CertificationResultTestTask;
import gov.healthit.chpl.testdata.CertificationResultTestData;
import gov.healthit.chpl.testprocedure.CertificationResultTestProcedure;
import gov.healthit.chpl.teststandard.CertificationResultTestStandard;
import gov.healthit.chpl.testtool.CertificationResultTestTool;
import gov.healthit.chpl.util.DeprecatedDecisionSupportData;
import lombok.Data;

@Data
public class CertificationResultDTO implements Serializable {
    private static final long serialVersionUID = 4640517836460510236L;
    private Long id;
    private Long certificationCriterionId;
    private Long certifiedProductId;
    private Date creationDate;
    private Boolean deleted;
    private Boolean sed;
    private Boolean successful;
    private Boolean g1Success;
    private Boolean g2Success;
    private Boolean attestationAnswer;
    private String apiDocumentation;
    private String exportDocumentation;
    private String documentationUrl;
    private String useCases;
    private String serviceBaseUrlList;
    @Deprecated
    @DeprecatedResponseField(message = "This field will be removed.", removalDate = "2026-12-28")
    @DeprecatedDecisionSupportData
    private String riskManagementSummaryInformation;
    private String privacySecurityFramework;
    private Date lastModifiedDate;
    private Long lastModifiedUser;

    private List<CertificationResultUcdProcessDTO> ucdProcesses;
    private List<CertificationResultFunctionalityTested> functionalitiesTested;
    private List<CertificationResultTestProcedure> testProcedures;
    private List<CertificationResultTestData> testData;
    private List<CertificationResultTestTool> testTools;
    private List<CertificationResultTestStandard> testStandards;
    private List<CertificationResultAdditionalSoftwareDTO> additionalSoftware;
    private List<CertificationResultTestTask> testTasks;

    public CertificationResultDTO() {
        ucdProcesses = new ArrayList<CertificationResultUcdProcessDTO>();
        additionalSoftware = new ArrayList<CertificationResultAdditionalSoftwareDTO>();
        testStandards = new ArrayList<CertificationResultTestStandard>();
        testTools = new ArrayList<CertificationResultTestTool>();
        testData = new ArrayList<CertificationResultTestData>();
        testProcedures = new ArrayList<CertificationResultTestProcedure>();
        functionalitiesTested = new ArrayList<CertificationResultFunctionalityTested>();
        testTasks = new ArrayList<CertificationResultTestTask>();
    }

    public CertificationResultDTO(CertificationResultEntity entity) {
        this();
        this.id = entity.getId();
        this.certificationCriterionId = entity.getCertificationCriterionId();
        this.certifiedProductId = entity.getCertifiedProductId();
        this.creationDate = entity.getCreationDate();
        this.sed = entity.getSed();
        this.g1Success = entity.getG1Success();
        this.g2Success = entity.getG2Success();
        this.attestationAnswer = entity.getAttestationAnswer();
        this.apiDocumentation = entity.getApiDocumentation();
        this.exportDocumentation = entity.getExportDocumentation();
        this.documentationUrl = entity.getDocumentationUrl();
        this.useCases = entity.getUseCases();
        this.serviceBaseUrlList = entity.getServiceBaseUrlList();
        this.riskManagementSummaryInformation = entity.getRiskManagementSummaryInformation();
        this.privacySecurityFramework = entity.getPrivacySecurityFramework();
        this.successful = entity.getSuccess();
        this.deleted = entity.getDeleted();
        this.lastModifiedDate = entity.getLastModifiedDate();
        this.lastModifiedUser = entity.getLastModifiedUser();
    }

    public CertificationResultDTO(CertificationResult domain) {
        this();
        this.sed = domain.getSed();
        this.g1Success = domain.getG1Success();
        this.g2Success = domain.getG2Success();
        this.attestationAnswer = domain.getAttestationAnswer();
        this.apiDocumentation = domain.getApiDocumentation();
        this.exportDocumentation = domain.getExportDocumentation();
        this.documentationUrl = domain.getDocumentationUrl();
        this.useCases = domain.getUseCases();
        this.serviceBaseUrlList = domain.getServiceBaseUrlList();
        this.riskManagementSummaryInformation = domain.getRiskManagementSummaryInformation();
        this.privacySecurityFramework = domain.getPrivacySecurityFramework();
        this.successful = domain.getSuccess();
    }
}
