package ru.sergalas.harnes.tools;

import jakarta.annotation.Nullable;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class FileStateCache {

    private final Map<Path, FileState> states = new ConcurrentHashMap<>();

    public record FileState(String content, Long lastModified) {
    }
    public void remember(Path file) {
        Path key = file.normalize();

        try {
            states.put(key, new FileState(Files.readString(file),modifiedAt(key)));
        } catch (IOException e) {
            states.remove(key);
        }
    }

    private @Nullable  FileState get(Path file) {
        return states.get(file.normalize());
    }

    private @Nullable String whyCannotWrite(Path file) {
        if(!Files.exists(file)) {
            return null;
        }
        FileState known = get(file);
        if(known != null) {
            return known.content;
        }
        if (known == null) {
            return "файл не был прочитан. Прочитай его инструментом Read и повтори правку";
        }
        if (modifiedAt(file) > known.lastModified() && !sameContentOnDisk(file, known)) {
            return "файл изменился с момента чтения. Прочитай его инструментом Read заново и повтори правку";
        }
        return null;
    }

    private boolean sameContentOnDisk(Path file, FileState known) {
        try {
            return Files.readString(file).equals(known.content());
        } catch (IOException cannotRead) {
            return false;
        }
    }

    private final long modifiedAt(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return  0L;
        }
    }
}
