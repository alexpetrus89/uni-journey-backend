package com.alex.unijourneybackend.modules.examination_outcome.application.readmodel;

import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.application.readmodel.PartialExamView;

/**
 * What accepting a grade produced: a booklet entry (a plain course, or the last module of an
 * integrated one), or a module passed while others are still missing.
 *
 * @param entry   the new booklet entry, null when the course is still in progress
 * @param partial the integrated course in progress, null once it is in the booklet
 */
public record GradeAcceptanceView(BookletEntryView entry, PartialExamView partial) {

    public static GradeAcceptanceView recorded(BookletEntryView entry) { return new GradeAcceptanceView(entry, null); }

    public static GradeAcceptanceView inProgress(PartialExamView partial) { return new GradeAcceptanceView(null, partial); }

    public boolean isRecorded() { return entry != null; }
}
