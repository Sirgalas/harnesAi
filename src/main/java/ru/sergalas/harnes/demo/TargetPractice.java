package ru.sergalas.harnes.demo;

/**
 * Мишень для занятий. Агент правит <b>её</b>, а не боевой код.
 *
 * <p>Результат правки пишет языковая модель, и он разный при каждом прогоне.
 * Если бы агент правил настоящий класс, состояние проекта после демонстрации
 * было бы у всех своё. Мишень одна и та же у всех, а после прогона
 * возвращается одной командой:
 *
 * <pre>git checkout -- src/main/java/com/harness/demo/TargetPractice.java</pre>
 *
 * <p>В работе агента класс не участвует: бином не является, из кода проекта
 * его никто не зовёт.
 */
public final class TargetPractice {

    private TargetPractice() {
    }

    /**
     * Имя пакета по пути к исходнику.
     *
     * <p>{@code "src/main/java/com/harness/agent/Agent.java"} → {@code "com.harness.agent"}
     *
     * @param sourcePath путь к java-файлу от корня проекта, через прямые слэши
     * @return имя пакета через точки
     */
    public static SourceLocation packageOf(String sourcePath) {
        if (sourcePath == null || !sourcePath.startsWith("src/main/java")) {
            throw new IllegalArgumentException("Путь должен начинаться с 'src/main/java'");
        }

        int index = sourcePath.lastIndexOf("/java");
        if (index < 0) {
            throw new IllegalArgumentException("Неверный путь: " + sourcePath);
        }

        String packagePart = sourcePath.substring(index + 6); // после "/java"
        String className = sourcePath.substring(sourcePath.lastIndexOf('/') + 1, sourcePath.length() - 4); // имя класса без ".java"
        
        return new SourceLocation(packagePart.replace("/", "."), className);
    }
}
