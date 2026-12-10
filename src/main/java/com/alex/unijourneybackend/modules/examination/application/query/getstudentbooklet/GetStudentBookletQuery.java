package com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;

/**
 * @param username il principal name (username di login) dello studente autenticato
 * @param register la matricola di una delle sue carriere; null per la carriera corrente
 */
public record GetStudentBookletQuery(String username, String register) implements Query<List<BookletEntryView>> {

    public GetStudentBookletQuery(String username) { this(username, null); }
}
