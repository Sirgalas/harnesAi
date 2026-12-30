package ru.sergalas.harnes.context;

import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import ru.sergalas.harnes.agent.AgentProperty;
import ru.sergalas.harnes.agent.ProjectMemoryLoader;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component

public class ContextManager {
    private final GitStatusProvider gitStatusProvider;
    private final ProjectMemoryLoader projectMemoryLoader;
    private final SystemPromptBuilder systemPromptBuilder;
    private final Path workspaceDir;
    private @Nullable String cached;

    public ContextManager(
            GitStatusProvider gitStatusProvider,
            ProjectMemoryLoader projectMemoryLoader,
            SystemPromptBuilder systemPromptBuilder,
            AgentProperty agentProperty
    ) {
        this.gitStatusProvider = gitStatusProvider;
        this.projectMemoryLoader = projectMemoryLoader;
        this.systemPromptBuilder = systemPromptBuilder;
        this.workspaceDir = Path.of(agentProperty.workspaceRoot()).toAbsolutePath().normalize();
    }

    public String systemPrompt() {
        if(cached == null) {
            cached = systemPromptBuilder.build(dynamicContext());
        }
       return cached;
    }

    private List<String> dynamicContext() {
        List<String> sections = new ArrayList<>();
        sections.add(environment());
        String gitStatus = gitStatusProvider.describe();
        if(gitStatus != null) {
            sections.add("# Гит репозиторий\n" + gitStatus);
        }
        ProjectMemoryLoader memoryLoader = projectMemoryLoader;
        if(memoryLoader != null) {
            sections.add("# Заметки для проекта (%s)\n%s".formatted(ProjectMemoryLoader.MEMORY_FILE, memoryLoader));
        }
        return sections;
    }



    private String environment() {
        return """
                # Окружение 
                Этот раздел и следующие за ним были подготовлены для тебя до того, как разговор начался
                                и они уже являются корректными. Отвечайте непосредственно от них.
                Не ищи в проекте, чтобы заново узнать, где ты находишься, в какой ветке находишься, что не загружено
                или что это за проект — ты уже знаешь.
                                Рабочий каталог: %s
                Платформа: %s
                Сегодня: %s"""
                .formatted(workspaceDir, System.getProperty("os.name"), LocalDate.now());
    }
}
