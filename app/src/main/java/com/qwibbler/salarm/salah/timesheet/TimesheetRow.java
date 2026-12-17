package com.qwibbler.salarm.salah.timesheet;

import java.util.Date;
import java.util.List;

public class TimesheetRow {

    public final Date date;
    public final String formattedDate;
    public final List<String> cellValues;

    public TimesheetRow(Date date, String formattedDate, List<String> cellValues) {
        this.date = date;
        this.formattedDate = formattedDate;
        this.cellValues = cellValues;
    }
}
