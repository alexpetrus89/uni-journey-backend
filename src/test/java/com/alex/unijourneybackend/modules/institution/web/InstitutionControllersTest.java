package com.alex.unijourneybackend.modules.institution.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.institution.InstitutionFixtures;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.application.command.changelogo.ChangeInstitutionLogoCommand;
import com.alex.unijourneybackend.modules.institution.application.command.savenotice.AddNoticeCommand;
import com.alex.unijourneybackend.modules.institution.application.command.updateprofile.UpdateInstitutionCommand;
import com.alex.unijourneybackend.modules.institution.application.query.getlogo.GetInstitutionLogoQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getnotices.GetNoticesOfTodayQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getnotices.GetNoticesQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getprofile.GetInstitutionQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getsettings.GetInstitutionSettingsQuery;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;
import com.alex.unijourneybackend.modules.institution.domain.model.NoticeLevel;
import com.alex.unijourneybackend.modules.institution.web.controller.InstitutionController;
import com.alex.unijourneybackend.modules.institution.web.controller.InstitutionSettingsController;

class InstitutionControllersTest {

    private static final String SETTINGS = "/api/v1/institution-settings";
    private static final Notice NOTICE = new Notice(UUID.randomUUID(), NoticeLevel.WARNING, "Chiuso", "Closed",
        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 6));

    private final CommandBus commandBus = mock(CommandBus.class);
    private final QueryBus queryBus = mock(QueryBus.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
        new InstitutionController(queryBus), new InstitutionSettingsController(commandBus, queryBus)).build();

    @Test
    void everybodyReadsTheProfileAndTheNoticesOfToday() throws Exception {
        when(queryBus.dispatch(any(GetInstitutionQuery.class))).thenReturn(InstitutionFixtures.directory(Language.IT).current());
        when(queryBus.dispatch(any(GetNoticesOfTodayQuery.class))).thenReturn(List.of(NOTICE));

        mvc.perform(get("/api/v1/institution")).andExpect(status().isOk())
            .andExpect(jsonPath("$.shortName").value("UniLevante"))
            .andExpect(jsonPath("$.phone").value("+39 080 111 1111"));
        mvc.perform(get("/api/v1/institution/notices")).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].italian").value("Chiuso"))
            .andExpect(jsonPath("$[0].level").value("WARNING"));
    }

    @Test
    void theLogoMayBeKeptByTheBrowserAndMayBeMissing() throws Exception {
        when(queryBus.dispatch(any(GetInstitutionLogoQuery.class)))
            .thenReturn(Optional.of(new InstitutionLogo("image/png", new byte[] { 1, 2 }))).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/institution/logo")).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_PNG))
            .andExpect(content().bytes(new byte[] { 1, 2 }))
            .andExpect(header().string("Cache-Control", containsString("public")));
        mvc.perform(get("/api/v1/institution/logo")).andExpect(status().isNotFound());
    }

    @Test
    void theSettingsSayWhatCanBeDone() throws Exception {
        when(queryBus.dispatch(any(GetInstitutionSettingsQuery.class))).thenReturn(settings(null)).thenReturn(settings("v1"));
        when(queryBus.dispatch(any(GetNoticesQuery.class))).thenReturn(List.of(NOTICE));

        mvc.perform(get(SETTINGS)).andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(3))
            .andExpect(jsonPath("$.links[*].rel").value(contains("self", "edit", "change-logo")));
        mvc.perform(get(SETTINGS)).andExpect(jsonPath("$.links[*].rel").value(hasItem("remove-logo")));
        mvc.perform(get(SETTINGS + "/notices")).andExpect(status().isOk())
            .andExpect(jsonPath("$.links[*].rel").value(contains("self", "add-notice")))
            .andExpect(jsonPath("$.content[0].links[*].rel").value(contains("edit", "delete")));
    }

    @Test
    void theProfileIsSavedOnTopOfTheVersionRead() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(settings(null));

        mvc.perform(put(SETTINGS).contentType(MediaType.APPLICATION_JSON).content("""
            {"name": "Università del Levante", "englishName": "Levante University", "shortName": "UniLevante", "color": "#7A1F3D",
             "address": "Corso Levante 10, 70100 Bari", "phone": "+39 080 111 1111", "email": "segreteria@levante.test",
             "website": "https://www.levante.test", "language": "IT", "version": 3}""")).andExpect(status().isOk());

        verify(commandBus).dispatch(new UpdateInstitutionCommand(InstitutionFixtures.levante(Language.IT), 3));
    }

    @Test
    void aProfileWithoutItsVersionIsRefused() throws Exception {
        mvc.perform(put(SETTINGS).contentType(MediaType.APPLICATION_JSON).content("""
            {"name": "A", "shortName": "A", "color": "#000000", "language": "IT"}""")).andExpect(status().isBadRequest());

        verifyNoInteractions(commandBus);
    }

    @Test
    void theLogoIsTheBodyOfTheRequest() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(settings("v2"));

        mvc.perform(put(SETTINGS + "/logo").contentType(MediaType.IMAGE_PNG).content(new byte[] { 9 })).andExpect(status().isOk());
        mvc.perform(put(SETTINGS + "/logo").contentType("image/svg+xml").content("<svg/>")).andExpect(status().isUnsupportedMediaType());

        ArgumentCaptor<ChangeInstitutionLogoCommand> command = ArgumentCaptor.captor();
        verify(commandBus).dispatch(command.capture());
        assertThat(command.getValue().content()).containsExactly(9);
    }

    @Test
    void aNewNoticeGetsItsIdHere() throws Exception {
        when(commandBus.dispatch(any())).thenReturn(List.of(NOTICE));

        mvc.perform(post(SETTINGS + "/notices").contentType(MediaType.APPLICATION_JSON).content("""
            {"level": "INFO", "italian": "Ciao", "english": "Hello", "startsOn": "2027-01-01", "endsOn": "2027-01-02"}"""))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.content[0].id").value(not(containsString("null"))));

        ArgumentCaptor<AddNoticeCommand> command = ArgumentCaptor.captor();
        verify(commandBus).dispatch(command.capture());
        assertThat(command.getValue().notice().endsOn()).isEqualTo(LocalDate.of(2027, 1, 2));
    }

    private static InstitutionSettings settings(String logoVersion) {
        return new InstitutionSettings(InstitutionFixtures.levante(Language.IT), logoVersion, 3);
    }
}
