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
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;

@RequiredArgsConstructor
@Component
public class GrepTool implements Tool<GrepTool.Input> {
    private static final int MAX_MATCHES = 100;

    private final WorkspaceGuard workspaceGuard;

    public enum OutputMode {
        FILES_WITH_MATCHES,
        CONTENT,
        COUNT
    }

    @Override
    public String name() {
        return "Grep";
    }

    @Override
    public String description() {
        return """
            Выполняет поиск внутри файлов с помощью регулярного выражения. Используй это, когда будешь знать
                что написано в коде, но не в каком файле это написано.

                Использование:
                - Режимы вывода: FILES_WITH_MATCHES выводит пути (по умолчанию), CONTENT показывает совпадающие
                  строки с номерами, COUNT показывает количество совпадений в каждом файле
                - Сузь область поиска с помощью глобуса, например **/*.java
                - Сначала выбери FILES_WITH_MATCHES, затем прочитай нужный файл с помощью Read
                - Возвращай не более %d совпадений
            
            """.formatted(MAX_MATCHES);
    }

    @Override
    public Class<Input> inputType() {
        return Input.class;
    }

    @Override
    public ToolResult call(Input input) {
        if(input.pattern() == null || input.pattern().isEmpty()) {
            return ToolResult.error("не указан шаблон поискаЖ заполни поле pattern - например \"@Test\" или \"class .*Tool\"");
        }
        int flags = Boolean.TRUE == input.ignoreCase() ? Pattern.CASE_INSENSITIVE : 0;
        Pattern regexp;
        try {
            regexp = Pattern.compile(input.pattern(), flags);
        } catch (PatternSyntaxException e) {
            return ToolResult.error("некорректное регулярное выражение: " + e.getMessage());
        }
        Path root;
        try {
            root = input.path() == null ? workspaceGuard.getRoot() : workspaceGuard.resolve(input.path());
        } catch (WorkspaceViolationException e) {
            return ToolResult.error(e.getMessage());
        }
        if(!Files.isDirectory(root)) {
            return ToolResult.error("Папка не найдена" + input.path());
        }

        PathMatcher glob = input.glob() == null ? null : GlobTool.matcherFor(input.glob());
        List<Path> files;
        try(Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(path -> !Ignored.contains(root, path))
                .filter(path -> glob == null || glob.matches(root.relativize(path)))
                .toList();
        } catch (IOException e) {
            return ToolResult.error("не удалось обойти папку: " + e.getMessage());
        }

        OutputMode mode = input.outputMode() == null ? OutputMode.FILES_WITH_MATCHES : input.outputMode();

        return switch(mode){
            case COUNT -> renderCounts(files, regexp, input.pattern());
            case FILES_WITH_MATCHES -> renderFiles(files, regexp, input.pattern());
            case CONTENT -> renderContent(files,regexp, input.pattern());
        };
    }

    private ToolResult renderContent(List<Path> files, Pattern regexp, String pattern) {
        StringBuilder out = new StringBuilder();
        int shown = 0;
        for (Path file : files) {
            List<String> lines = lines(file);
            for (int i = 0; i < lines.size() && shown < MAX_MATCHES; i++) {
                if(regexp.matcher(lines.get(i)).find()) {
                    out.append("%s:%d:%s%n".formatted(workspaceGuard.relativize(file), i + 1, lines.get(i).strip()));
                    shown++;
                }
                if(shown >= MAX_MATCHES) {
                    out.append("… показаны первые %d совпадений, уточни шаблон".formatted(MAX_MATCHES));
                    break;
                }
            }
        }
        return shown == 0 ? nothingFound(pattern) : ToolResult.ok(out.toString());
    }

    private ToolResult renderFiles(List<Path> files, Pattern regexp, String pattern) {
        List<String> hits = new ArrayList<>();
        for(Path file : files) {
            if(lines(file).stream().anyMatch(line -> regexp.matcher(line).find())) {
                hits.add(workspaceGuard.relativize(file));
            }
            if(hits.size() > MAX_MATCHES) {
                break;
            }
        }
        return ToolResult.ok(String.join("\n", hits)
                + "\n\nЭто только пути, содержимое файлов не прочитано."
                + " Если вопрос о том, что делает код, вызови сейчас Read по пути выше.");
    }

    private ToolResult nothingFound(String pattern) {
        return ToolResult.ok("совпадений не найдено %s".formatted(pattern));
    }

    private ToolResult renderCounts(List<Path> files, Pattern regexp, String pattern) {
        List<String> rows = new ArrayList<>();
        long total = 0;
        for (Path file : files) {
            long count = lines(file).stream().filter(line -> regexp.matcher(line).find()).count();
            if(count > 0 ) {
                rows.add("%s : %d".formatted(workspaceGuard.relativize(file), count));
                total += count;
            }
        }
        if(rows.isEmpty()) {
            return nothingFound(pattern);
        }
        rows.add("Всего совпадений: %d в %d файлах");
        return ToolResult.ok(String.join("\n", rows));
    }

    private static List<String> lines(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (MalformedInputException notText) {
            return List.of();
        } catch (IOException cannotRead) {
            return List.of();
        }
    }

    @Override
    public  String renderToolUseMessage(Input input) {
        return input.pattern() == null ? tag() : tag() +" "+input.pattern();
    }

    public record Input (
            @ToolParam(description = "Регулярное выражение для поиска")
            String pattern,

            @Nullable @ToolParam(required = false, description = "Каталог для поиска, по умолчанию — корень проекта")
            String path,

            @Nullable @ToolParam(required = false, description = "Искать только файлы, соответствующие этому глобу, например **/*.java")
            String glob,

            @Nullable @ToolParam(required = false, description = """
                    FILES_WITH_MATCHES списки путей (по умолчанию),
                    CONTENT показывает совпадающие строки,
                    COUNT показывает количество совпадений
                    """)
            OutputMode outputMode,

            @Nullable @ToolParam(required = false, description = "поиск без учета регистра")
            Boolean ignoreCase
    ){}
}
