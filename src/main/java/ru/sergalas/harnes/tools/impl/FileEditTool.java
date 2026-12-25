package ru.sergalas.harnes.tools.impl;

import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import ru.sergalas.harnes.tools.Tool;
import ru.sergalas.harnes.tools.ToolContext;
import ru.sergalas.harnes.tools.ToolResult;
import ru.sergalas.harnes.tools.WorkspaceGuard;

@Component
@RequiredArgsConstructor
public class FileEditTool<I> implements Tool<FileEditTool.Input> {

    private final WorkspaceGuard workspaceGuard;

    @Override
    public String name() {
        return "";
    }

    @Override
    public String description() {
        return "";
    }

    @Override
    public Class<Input> inputType() {
        return null;
    }

    @Override
    public ToolResult call(Input input, ToolContext context) {
        return null;
    }

    public record Input(
            @ToolParam(description = "Path to the file, relative to the project root")
            String filePath,

            @ToolParam(description = "Exact text to replace, whitespace included")
            String oldString,

            @ToolParam(description = "Text to put in its place")
            String newString,

            @Nullable
            @ToolParam(required = false, description = "Replace every occurrence instead of failing on duplicates")
            Boolean replaceAll) {

    }
}
