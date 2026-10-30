package com.alex.unijourneybackend.modules.degree_course.web.dto;

import java.util.Comparator;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.study.domain.enums.DegreeType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class DegreeCourseDto {

    // instance variables
    private DegreeCourseId id;

    @NotNull
    @Size(min = 3, max = 100)
    private String name;

    @NotNull
    private DegreeType graduationClass;

    private int duration;


    // constructors
    public DegreeCourseDto() {}


    public DegreeCourseDto(DegreeCourseId id, String name, DegreeType graduationClass, int duration) {
        this.id = id;
        this.name = name;
        this.graduationClass = graduationClass;
        this.duration = duration;
    }


    // getters
    public DegreeCourseId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public DegreeType getGraduationClass() {
        return graduationClass;
    }

    public int getDuration() {
        return duration;
    }


    // setters
    public void setId(DegreeCourseId id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setGraduationClass(DegreeType graduationClass) {
        this.graduationClass = graduationClass;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }


    public static final Comparator<DegreeCourseDto> BY_GRADUATION =
        Comparator.comparingInt((DegreeCourseDto dto) -> dto.getGraduationClass().getLevel());

    public static final Comparator<DegreeCourseDto> BY_NAME =
        Comparator.nullsLast(Comparator.comparing(dto -> dto.getName(), String.CASE_INSENSITIVE_ORDER));

}
