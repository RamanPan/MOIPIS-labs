package ru.moipis.workflow.condition.model;

public record RelatedProcess(String link, String field, String aggregate, String parameterId) {
    public RelatedProcess(String link, String field, String aggregate) {
        this(link, field, aggregate, null);
    }

    public RelatedProcess {
        if (link == null || link.isBlank()
                || !("state".equals(field) || "last_action".equals(field) || "parameter".equals(field))
                || ("parameter".equals(field) ? parameterId == null || parameterId.isBlank() : parameterId != null)
                || !"all".equals(aggregate)) {
            throw new IllegalArgumentException("Invalid related process field, parameter, link or aggregate");
        }
    }
}
