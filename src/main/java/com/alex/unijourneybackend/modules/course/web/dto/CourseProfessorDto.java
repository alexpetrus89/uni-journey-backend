package com.alex.unijourneybackend.modules.course.web.dto;

/**
 * Docente di un corso, come visto da un visitatore del catalogo pubblico:
 * solo nome e cognome, nessun identificativo.
 */
public record CourseProfessorDto(String firstName, String lastName) {

    public String getFullName() {
        return firstName + " " + lastName;
    }


}