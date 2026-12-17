package com.ejia.office.data;

public class Models {
    public static class RateItem {
        public final String symbol, name, code, value, unit, change, percent, dateLabel;
        public final boolean up;

        public RateItem(String symbol, String name, String code, String value, String unit,
                        String change, String percent, boolean up, String dateLabel) {
            this.symbol = symbol;
            this.name = name;
            this.code = code;
            this.value = value;
            this.unit = unit;
            this.change = change;
            this.percent = percent;
            this.up = up;
            this.dateLabel = dateLabel;
        }
    }

    public static class NewsItem {
        public final int id;
        public final String category, title, summary, date, body;
        public final int readMinutes;

        public NewsItem(int id, String category, String title, String summary, String date, int readMinutes, String body) {
            this.id = id;
            this.category = category;
            this.title = title;
            this.summary = summary;
            this.date = date;
            this.readMinutes = readMinutes;
            this.body = body;
        }
    }
}
