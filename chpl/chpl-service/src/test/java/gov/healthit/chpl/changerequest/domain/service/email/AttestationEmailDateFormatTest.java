package gov.healthit.chpl.changerequest.domain.service.email;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import gov.healthit.chpl.attestation.domain.AttestationPeriod;
import gov.healthit.chpl.attestation.domain.AttestationPeriodDeveloperException;
import gov.healthit.chpl.attestation.manager.AttestationExceptionEmail;
import gov.healthit.chpl.changerequest.domain.ChangeRequest;
import gov.healthit.chpl.changerequest.domain.ChangeRequestAttestationSubmission;
import gov.healthit.chpl.dao.DeveloperDAO;
import gov.healthit.chpl.domain.Developer;
import gov.healthit.chpl.domain.auth.User;
import gov.healthit.chpl.email.ChplEmailFactory;
import gov.healthit.chpl.email.ChplHtmlEmailBuilder;
import gov.healthit.chpl.email.EmailBuilder;
import gov.healthit.chpl.form.Form;
import gov.healthit.chpl.form.SectionHeading;
import gov.healthit.chpl.permissions.ResourcePermissions;
import gov.healthit.chpl.permissions.ResourcePermissionsFactory;

public class AttestationEmailDateFormatTest {
    private Locale originalLocale;
    private ChplEmailFactory emailFactory;
    private ChplHtmlEmailBuilder htmlEmailBuilder;
    private ResourcePermissionsFactory resourcePermissionsFactory;
    private ResourcePermissions resourcePermissions;
    private DeveloperDAO developerDao;

    @BeforeEach
    public void setup() throws Exception {
        originalLocale = Locale.getDefault();
        Locale.setDefault(Locale.US);

        emailFactory = Mockito.mock(ChplEmailFactory.class);
        EmailBuilder emailBuilder = Mockito.mock(EmailBuilder.class);
        Mockito.when(emailFactory.emailBuilder()).thenReturn(emailBuilder);
        Mockito.when(emailBuilder.recipients(ArgumentMatchers.anyList())).thenReturn(emailBuilder);
        Mockito.when(emailBuilder.subject(ArgumentMatchers.anyString())).thenReturn(emailBuilder);
        Mockito.when(emailBuilder.htmlMessage(ArgumentMatchers.anyString())).thenReturn(emailBuilder);

        htmlEmailBuilder = Mockito.mock(ChplHtmlEmailBuilder.class);
        Mockito.when(htmlEmailBuilder.initialize()).thenReturn(htmlEmailBuilder);
        Mockito.when(htmlEmailBuilder.heading(ArgumentMatchers.anyString())).thenReturn(htmlEmailBuilder);
        Mockito.when(htmlEmailBuilder.paragraph(ArgumentMatchers.anyString(), ArgumentMatchers.anyString())).thenReturn(htmlEmailBuilder);
        Mockito.when(htmlEmailBuilder.footer(ArgumentMatchers.any())).thenReturn(htmlEmailBuilder);
        Mockito.when(htmlEmailBuilder.getTableHtml(ArgumentMatchers.anyList(), ArgumentMatchers.anyList(), ArgumentMatchers.anyString())).thenReturn("<table></table>");
        Mockito.when(htmlEmailBuilder.build()).thenReturn("<html></html>");

        resourcePermissionsFactory = Mockito.mock(ResourcePermissionsFactory.class);
        resourcePermissions = Mockito.mock(ResourcePermissions.class);
        Mockito.when(resourcePermissionsFactory.get()).thenReturn(resourcePermissions);
        Mockito.when(resourcePermissions.getAllUsersOnDeveloper(ArgumentMatchers.any())).thenReturn(new ArrayList<User>());

        developerDao = Mockito.mock(DeveloperDAO.class);
        Mockito.when(developerDao.getById(1L)).thenReturn(Developer.builder()
                .id(1L)
                .name("Acme Dev")
                .build());
    }

    @AfterEach
    public void tearDown() {
        Locale.setDefault(originalLocale);
    }

    @Test
    public void send_attestationSubmittedWithYearEndDate_usesCalendarYear() throws Exception {
        AttestationSubmittedEmail email = new AttestationSubmittedEmail(
                emailFactory, htmlEmailBuilder, resourcePermissionsFactory, developerDao,
                "Submitted", "Developer %s submitted for %s");

        email.send(buildAttestationChangeRequest());

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(htmlEmailBuilder).paragraph(ArgumentMatchers.eq(""), bodyCaptor.capture());
        assertEquals("Developer Acme Dev submitted for Jul 01, 2026 - Dec 31, 2026", bodyCaptor.getValue());
    }

    @Test
    public void send_attestationUpdatedWithYearEndDate_usesCalendarYear() throws Exception {
        AttestationUpdatedEmail email = new AttestationUpdatedEmail(
                emailFactory, htmlEmailBuilder, resourcePermissionsFactory, developerDao,
                "Updated", "Developer %s updated for %s");

        email.send(buildAttestationChangeRequest());

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(htmlEmailBuilder).paragraph(ArgumentMatchers.eq(""), bodyCaptor.capture());
        assertEquals("Developer Acme Dev updated for Jul 01, 2026 - Dec 31, 2026", bodyCaptor.getValue());
    }

    @Test
    public void send_attestationExceptionWithYearEndDate_usesCalendarYear() throws Exception {
        Mockito.when(resourcePermissions.isUserRoleOnc()).thenReturn(true);
        AttestationExceptionEmail email = new AttestationExceptionEmail(
                emailFactory, htmlEmailBuilder, resourcePermissionsFactory,
                "Reopened", "%s reopened until %s");
        AttestationPeriodDeveloperException exception = AttestationPeriodDeveloperException.builder()
                .developer(Developer.builder()
                        .id(1L)
                        .name("Acme Dev")
                        .build())
                .exceptionEnd(LocalDate.parse("2026-12-31"))
                .build();

        email.send(exception);

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(htmlEmailBuilder).paragraph(ArgumentMatchers.eq(""), bodyCaptor.capture());
        assertEquals("ONC reopened until Dec 31, 2026", bodyCaptor.getValue());
    }

    private ChangeRequest buildAttestationChangeRequest() {
        return ChangeRequest.builder()
                .developer(Developer.builder()
                        .id(1L)
                        .name("Acme Dev")
                        .build())
                .details(ChangeRequestAttestationSubmission.builder()
                        .attestationPeriod(AttestationPeriod.builder()
                                .periodStart(LocalDate.parse("2026-07-01"))
                                .periodEnd(LocalDate.parse("2026-12-31"))
                                .build())
                        .form(Form.builder()
                                .sectionHeadings(new ArrayList<SectionHeading>())
                                .build())
                        .build())
                .build();
    }
}
