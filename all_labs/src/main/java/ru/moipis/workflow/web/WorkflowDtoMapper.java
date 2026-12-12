package ru.moipis.workflow.web;

import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.repository.model.record.StoreData;
import ru.moipis.workflow.template.model.record.ProcessTemplate;
import ru.moipis.workflow.web.dto.record.UserDto;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WorkflowDtoMapper {
    private WorkflowDtoMapper() { }

    public static List<UserDto> userDtos(StoreData store) {
        Map<String, String> titles = new HashMap<>();
        store.roles().forEach(role -> titles.put(role.id(), role.title()));
        return store.users().stream().map(user -> {
            List<String> roles = user.roles() == null ? List.of() : user.roles().stream().sorted().toList();
            Map<String, String> roleTitles = new LinkedHashMap<>();
            roles.forEach(id -> roleTitles.put(id, titles.getOrDefault(id, id)));
            return new UserDto(user.id(), user.name(), roles, roleTitles);
        }).toList();
    }

    public static String actionTitle(ProcessTemplate template, String actionId) {
        return template.actions().stream().filter(a -> a.id().equals(actionId)).findFirst()
                .map(a -> a.title() == null ? actionId : a.title()).orElse(actionId);
    }

    public static String text(JsonNode value) {
        return value == null || value.isNull() || !value.isTextual() || value.textValue().isBlank() ? null : value.textValue();
    }
}
