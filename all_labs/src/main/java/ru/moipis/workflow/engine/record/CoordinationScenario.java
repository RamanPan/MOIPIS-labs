package ru.moipis.workflow.engine.record;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.moipis.workflow.engine.CoordinationSession;
import ru.moipis.workflow.engine.CoordinationSessionFactory;
import ru.moipis.workflow.engine.Task311Commands;
import ru.moipis.workflow.engine.model.record.CompositionDefinition;
import ru.moipis.workflow.engine.model.record.MetadataField;
import ru.moipis.workflow.repository.model.record.StoreData;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Каталог моделей и готовые объекты для запуска сценария. */
public record CoordinationScenario(StoreData catalog, List<ConfiguredObject> objects, boolean inheritTemplates,
                                   CompositionDefinition composition, List<MetadataField> metadataFields) {

    public CoordinationScenario {
        metadataFields = metadataFields == null ? List.of() : List.copyOf(metadataFields);
    }

    public CoordinationScenario(StoreData catalog, List<ConfiguredObject> objects) {
        this(catalog, objects, false, null, List.of());
    }

    public static CoordinationScenario tor() throws IOException {
        return resource("/seed/tor-3-2.json");
    }
    /** Читает сценарий из JSON, сохраняя точность дробных значений параметров. */
    public static CoordinationScenario read(InputStream input) throws IOException {
        return new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .readValue(input, CoordinationScenario.class);
    }

    public static CoordinationScenario demo() throws IOException {
        return resource("/seed/coordination-3-1-2.json");
    }

    public static CoordinationScenario task311() throws IOException {
        return resource("/seed/task-3-1-1.json");
    }

    private static CoordinationScenario resource(String name) throws IOException {
        try (InputStream input = CoordinationScenario.class.getResourceAsStream(name)) {
            return read(Objects.requireNonNull(input, name));
        }
    }

    /** Открывает сеанс 3-1-2 или 3-2 с поддержкой связанных процессов и событий. */
    public CoordinationSession open(Path log) throws IOException {
        return CoordinationSessionFactory.open(this, log);
    }

    /** Открывает сеанс 3-1-1 и возвращает обработчик JSON-команд для консоли и HTTP. */
    public Task311Commands openTask311(Path log) throws IOException {
        return CoordinationSessionFactory.openTask311(this, log);
    }
}
