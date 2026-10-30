package com.alex.unijourneybackend.modules.professor.web.dto;



import com.alex.unijourneybackend.common.validation.annotation.UniqueUsername;
import com.alex.unijourneybackend.common.validation.annotation.ValidProfessorCode;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;



public record ProfessorDto (

    // instance variables
    @NotBlank(message = "Username is mandatory")
    @Size(min = 4, max = 50, message = "username must be between 4 and 50 characters")
    @Email
    @UniqueUsername
    String username,

    @NotBlank(message = "First name is mandatory")
    @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
    String firstName,

    @NotBlank(message = "Last name is mandatory")
    @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
    String lastName,

    @NotBlank(message = "Tax code is mandatory")
    @ValidTaxCode
    String taxCode,

    @NotBlank(message = "Professor code is mandatory")
    @ValidProfessorCode
    String professorCode

) {

    public String getFullName() {
        return firstName + " " + lastName;
    }


}
