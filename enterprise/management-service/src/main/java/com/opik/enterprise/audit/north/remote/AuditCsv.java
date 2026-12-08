package com.opik.enterprise.audit.north.remote;

import com.opik.enterprise.audit.pl.AuditRecordView;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The audit log as the CSV file a platform admin hands to audit or security colleagues (US-AUD-03): rules.md §7's
 * ten fields in its order, times in the browser's time zone, names in the page's language. RFC 4180 quoting; a UTF-8
 * byte order mark so spreadsheet programs read Chinese correctly; a cell a spreadsheet would run as a formula is
 * prefixed with an apostrophe.
 */
final class AuditCsv {

    private static final String BOM = "﻿";
    private static final String LINE_END = "\r\n";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final List<String> COLUMNS_ZH = List.of("时间", "操作人", "类别", "操作", "对象", "工作区", "详情",
            "来源 IP", "结果", "记录编号");
    private static final List<String> COLUMNS_EN = List.of("Time", "Actor", "Category", "Action", "Target",
            "Workspace", "Details", "Source IP", "Result", "Record ID");

    private AuditCsv() {
    }

    /** {@code english} picks the English column and category, action and result names; Chinese otherwise. */
    static String of(List<AuditRecordView> records, ZoneId zone, boolean english) {
        StringBuilder csv = new StringBuilder(BOM);
        csv.append(line((english ? COLUMNS_EN : COLUMNS_ZH).stream()));
        records.forEach(record -> csv.append(line(Stream.of(
                TIME.format(record.occurredAt().atZone(zone)),
                record.actor(),
                english ? record.category().en() : record.category().zh(),
                english ? record.action().en() : record.action().zh(),
                record.target(),
                record.workspaceName(),
                record.detail(),
                record.sourceIp(),
                english ? record.result().en() : record.result().zh(),
                record.recordCode()))));
        return csv.toString();
    }

    private static String line(Stream<String> cells) {
        return cells.map(AuditCsv::cell).collect(Collectors.joining(",")) + LINE_END;
    }

    private static String cell(String value) {
        if (value == null) {
            return "";
        }
        String text = startsLikeAFormula(value) ? "'" + value : value;
        return text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")
                ? "\"" + text.replace("\"", "\"\"") + "\""
                : text;
    }

    private static boolean startsLikeAFormula(String value) {
        return !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0;
    }
}
