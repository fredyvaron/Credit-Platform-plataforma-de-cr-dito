package com.fredy.employees_service;

import com.fredy.employees_service.config.SecurityConfig;
import com.fredy.employees_service.controller.EmployeeController;
import com.fredy.employees_service.dto.EmployeeRequest;
import com.fredy.employees_service.entity.Employee;
import com.fredy.employees_service.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = EmployeeController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service",
        "app.internal.token=test-internal-token"
})
class EmployeeAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeService service;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/employees")).andExpect(status().isUnauthorized());
    }

    @Test
    void anyAuthenticatedUserCanRead() throws Exception {
        when(service.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/employees")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CAJERO"))))
                .andExpect(status().isOk());
    }

    @Test
    void nonHrUserCannotCreate() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_RIESGOS")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentNumber":"EMP-1","fullName":"Empleado","role":"CAJERO","officeId":1}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void hrAdministratorCanCreate() throws Exception {
        when(service.create(any(EmployeeRequest.class))).thenReturn(new Employee());

        mockMvc.perform(post("/api/employees")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ADMINISTRADOR_RRHH")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentNumber":"EMP-1","fullName":"Empleado","role":"CAJERO","officeId":1}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidEmployeePayload() throws Exception {
        mockMvc.perform(post("/api/employees")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ADMINISTRADOR_RRHH")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyHrAdministratorCanUpdateAndDeactivate() throws Exception {
        when(service.update(org.mockito.ArgumentMatchers.eq(1L), any(EmployeeRequest.class)))
                .thenReturn(new Employee());
        when(service.deactivate(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(new Employee());

        mockMvc.perform(put("/api/employees/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ADMINISTRADOR_RRHH")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentNumber":"EMP-1","fullName":"Empleado","role":"CAJERO","officeId":1}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/employees/1/deactivate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ADMINISTRADOR_RRHH"))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/employees/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CAJERO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentNumber":"EMP-1","fullName":"Empleado","role":"CAJERO","officeId":1}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void hrAdministratorCannotAssignPrivilegedRoles() throws Exception {
        when(service.create(any(EmployeeRequest.class)))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN));

        mockMvc.perform(post("/api/employees")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ADMINISTRADOR_RRHH")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentNumber":"EMP-1","fullName":"Empleado","role":"GERENTE_RIESGO","officeId":1}
                                """))
                .andExpect(status().isForbidden());
    }
}
