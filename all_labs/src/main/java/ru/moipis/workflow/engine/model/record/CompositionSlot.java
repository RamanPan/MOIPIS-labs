package ru.moipis.workflow.engine.model.record;

/** Лабораторная 3-2. Правило состава агрегата с классами владельца и узла и требуемым количеством узлов. */
public record CompositionSlot(String name, String ownerClass, String nodeClass, int count) {}
