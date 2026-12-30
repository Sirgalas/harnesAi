package ru.sergalas.harnes.agent;

import jakarta.annotation.Nullable;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class ProjectMemoryLoader {
    public static final String MEMORY_FILE = ".agents/HARNESS.md";
    private static final int MAX_CHARS = 8000;
    private final Path workspaceDir;

    public ProjectMemoryLoader(AgentProperty agentProperty) {
        this.workspaceDir = Path.of(agentProperty.workspaceRoot()).toAbsolutePath().normalize();
    }

    public @Nullable String load() {
        Path file = workspaceDir.resolve(MEMORY_FILE);
        if(!Files.isRegularFile(file)) {
            return null;
        }
        try{
            String content = Files.readString(file).strip();
            if(content.isEmpty()) {
                return null;
            }
            return content.length() > MAX_CHARS ? content.substring(0, MAX_CHARS) : content;
        } catch (IOException exception) {
            return null;
        }
    }
}
