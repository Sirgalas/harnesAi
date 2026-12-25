package ru.sergalas.harnes.tools.impl;

import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import ru.sergalas.harnes.exception.WorkspaceViolationException;
import ru.sergalas.harnes.tools.Ignored;
import ru.sergalas.harnes.tools.Tool;
import ru.sergalas.harnes.tools.ToolResult;
import ru.sergalas.harnes.tools.WorkspaceGuard;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@RequiredArgsConstructor
@Component
public class GlobTool implements Tool<GlobTool.Input> {
    private final WorkspaceGuard workspaceGuard;

    public static final int MAX_RESULTS = 100;

    @Override
    public String name() {
        return "Glob";
    }

    @Override
    public String description() {
        return """
                Находит файлы по шаблону имени. Используй этот способ, если знаешь, как называется файл,
                 но не знаешь, где он находится.
                
                Использование:
                - Поддерживает такие шаблоны, как "**/*.java" или "**/Tool*.java"
                - Возвращает пути относительно корня проекта, начиная с последнего измененного файла
                - Возвращает не более %d результатов
                """.formatted(MAX_RESULTS);
    }

    @Override
    public Class<Input> inputType() {
        return Input.class;
    }

    @Override
    public ToolResult call(Input input) {
        if(input.pattern() == null || input.pattern().isBlank()) {
            return ToolResult.error("Не указан шаблон поиска");
        }
        Path pathRoot;
        try {
            pathRoot = input.path() == null ? workspaceGuard.getRoot() : workspaceGuard.resolve(input.path());
        } catch (WorkspaceViolationException exception) {
            return ToolResult.error(exception.getMessage());
        }
        if(!Files.isDirectory(pathRoot)) {
            return ToolResult.error("Папка не найдена" + input.path());
        }
        PathMatcher matcher;
        try {
            matcher = matcherFor(input.pattern());
        } catch (IllegalArgumentException exception) {
            return ToolResult.error("не установленный шаблон '%s': '%s'".formatted(input.pattern(), exception.getMessage()));
        }
        List<Path> found;
        try (Stream<Path> walk = Files.walk(pathRoot)) {
            found = walk.filter(Files::isRegularFile)
                    .filter(path -> !Ignored.contains(pathRoot, path))
                .filter(path -> matcher.matches(pathRoot.relativize(path)))
                .sorted(Comparator.comparing(GlobTool::updatedAt).reversed())
                    .limit(MAX_RESULTS + 1)
                    .toList();

        } catch (IOException e) {
            return ToolResult.error("не удалось обойти папку %s'".formatted( e.getMessage()));
        }
        if(found.isEmpty()) {
            return ToolResult.ok("ничего не найдено по шаблону " + input.pattern());
        }

        StringBuilder out = new StringBuilder();
        found.stream().limit(MAX_RESULTS).forEach(path -> {
            out.append(workspaceGuard.relativize(path)).append('\n');
        });
        if (found.size() > MAX_RESULTS) {
            out.append("… показаны первые %d совпадений, уточни шаблон".formatted(MAX_RESULTS));
        }
        return ToolResult.ok(out.toString());
    }

    private static long updatedAt(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * {@code PathMatcher} из JDK требует для {@code **}{@code /} хотя бы один разделитель,
     * то есть файл в корне поиска таким шаблоном не находится. Модель же пишет его,
     * подразумевая «везде», — поэтому проверяем заодно и вариант без префикса.
     */
    static PathMatcher matcherFor(String pattern) {
        PathMatcher asWritten = FileSystems.getDefault().getPathMatcher("glob:" + pattern);
        if (!pattern.startsWith("**/")) {
            return asWritten;
        }
        PathMatcher atRoot = FileSystems.getDefault().getPathMatcher("glob:" + pattern.substring(3));
        return path -> asWritten.matches(path) || atRoot.matches(path);
    }

    @Override
    public  String renderToolUseMessage(Input input) {
        return input.pattern() == null ? tag() : tag() +" "+input.pattern();
    }

    public record Input (
            @ToolParam(description = "Glob pattern, for example **/*.java or **/Tool*.java")
            String pattern,
            @Nullable @ToolParam(required = false, description = "Directory to search in, defaults to project root")
            String path
    ) {    }
}
