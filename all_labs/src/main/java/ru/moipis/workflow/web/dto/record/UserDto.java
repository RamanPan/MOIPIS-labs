package ru.moipis.workflow.web.dto.record;

import java.util.List;
import java.util.Map;

/** Курсовая работа и лабораторная 3-1-1. Пользователь и его роли для выбора исполнителя в веб-интерфейсе. */
public record UserDto(String id, String name, List<String> roles, Map<String, String> roleTitles) { }
