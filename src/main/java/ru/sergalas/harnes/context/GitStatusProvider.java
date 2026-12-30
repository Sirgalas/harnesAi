package ru.sergalas.harnes.context;

import jakarta.annotation.Nullable;
import org.springframework.stereotype.Component;
import ru.sergalas.harnes.agent.AgentProperty;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class GitStatusProvider {

    static final int MAX_STATUS_CHARS = 2000;
    private static final int TIMEOUT_SECONDS = 5;

    private final Path workingDir;

    public GitStatusProvider(AgentProperty agentProperty) {
        this.workingDir = Path.of(agentProperty.workspaceRoot()).toAbsolutePath().normalize();
    }

    public @Nullable String describe() {
        if(!Files.isDirectory(workingDir.resolve(".git"))) {
            return null;
        }
        String branch = git("rev-parse","--abbrev-ref", "HEAD");
        if(branch ==  null) {
            return null;
        }
        String status = git("--no-optional-locks","status", "--short");
        String log = git("log", "--oneline", "-n","5");

        StringBuilder output = new StringBuilder();
        output.append("Вот состояние репозитория на начало работы. Состояние не обновляется по ходу\n");
        output.append("Текущая ветка: ").append(branch).append("\n");
        output.append("\n Измененные файлы: \n").append(truncate(status)).append("\n");
        if(log != null && !log.isEmpty()) {
            output.append("\n\nПоследние коммиты: \n").append(log);
        }
        return output.toString();
    }

    private static String truncate(@Nullable String status) {
        if (status == null || status.isBlank()) {
            return "(нет изменений)";
        }
        if (status.length() <= MAX_STATUS_CHARS) {
            return status;
        }
        return status.substring(0, MAX_STATUS_CHARS)
                + "\n… (обрезано) Полный список смотри командой git status";
    }


    /** Ошибка запуска — не повод падать: без git-контекста агент просто работает как раньше. */
    private @Nullable String git(String... args) {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        try {
            Process process = new ProcessBuilder(command)
                    .directory(workingDir.toFile())
                    .redirectErrorStream(false)
                    .start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return null;
            }
            return process.exitValue() == 0 ? output.strip() : null;
        } catch (IOException gitNotAvailable) {
            return null;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
