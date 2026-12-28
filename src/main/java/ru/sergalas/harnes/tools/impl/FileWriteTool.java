package ru.sergalas.harnes.tools.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import ru.sergalas.harnes.exception.WorkspaceViolationException;
import ru.sergalas.harnes.tools.Tool;
import ru.sergalas.harnes.tools.ToolContext;
import ru.sergalas.harnes.tools.ToolResult;
import ru.sergalas.harnes.tools.WorkspaceGuard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
@RequiredArgsConstructor
public class FileWriteTool implements Tool<FileWriteTool.Input> {

    private final WorkspaceGuard workspaceGuard;

    @Override
    public String name() {
        return "Write";
    }

    @Override
    public String description() {
        return """
                Записывает файл в локальную файловую систему, перезаписывая его, если он существует.
                Использование:
                - Используй этот инструмент, чтобы создать новый файл или полностью перезаписать существующий.
                - Если файл существует, ты ОБЯЗАН сначала прочитать его. Этот инструмент не сработает,
                  если ты не
                """;
    }

    @Override
    public Class<Input> inputType() {
        return Input.class;
    }

    @Override
    public boolean isReadOnly() {
        return false;
    }

    @Override
    public String renderToolUseMessage(Input input) {
        return input.filePath() == null ? tag() : tag() + " " + input.filePath();
    }


    @Override
    public ToolResult call(Input input, ToolContext context) {
        if (input.filePath() == null || input.filePath().isBlank()) {
            return ToolResult.error("не указан файл: заполни поле filePath");
        }
        if (input.content() == null) {
            return ToolResult.error("не указано содержимое: заполни поле content");
        }
        Path file;
        try {
            file = workspaceGuard.resolve(input.filePath());
        } catch (WorkspaceViolationException e) {
            return ToolResult.error(e.getMessage());
        }
        if (Files.isDirectory(file)) {
            return ToolResult.error(input.filePath() + " — это папка, а не файл");
        }
        String refusal = context.readFileState().whyCannotWrite(file);
        if (refusal != null) {
            return ToolResult.error("%s: %s".formatted(input.filePath(), refusal));
        }
        try {
            Path parrent = file.getParent();
            if (parrent != null) {
                Files.createDirectories(parrent);
            }
            Files.writeString(file,input.content());
        } catch (IOException e) {
            return ToolResult.error("не удалось записать %s: %s".formatted(input.filePath(), e.getMessage()));
        }
        context.readFileState().remember(file);
        return ToolResult.ok("записан %s, строк: %d"
                .formatted(input.filePath(), input.content().lines().count()));

    }

    public record Input(
            @ToolParam(description = "Path to the file, relative to the project root")
            String filePath,

            @ToolParam(description = "Full new content of the file")
            String content) {
    }
}
