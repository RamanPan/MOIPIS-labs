package ru.moipis.workflow.statemachine.factory.record;

import ru.moipis.workflow.catalog.model.record.ParameterDefinition;
import ru.moipis.workflow.template.model.record.ProcessTemplate;

import java.util.Map;

/**Исходные данные для создания автомата заказа из шаблона и эффективных параметров класса. */
public record StateMachineConfiguration(
        String classId,
        String initialStateId,
        ProcessTemplate template,
        Map<String, ParameterDefinition> effectiveParameters
) {
}
