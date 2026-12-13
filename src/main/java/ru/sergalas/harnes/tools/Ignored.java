package ru.sergalas.harnes.tools;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

public class Ignored {

    private static final Set<String> DIRECTORIES = Set.of(".git","target","build","node_modules",".idea",".mvm","ollama");

    public Ignored() {}

    public static boolean contains(Path root, Path candidate) {
        Path relative = root.relativize(candidate);
        for (Path segment : relative) {
            if(DIRECTORIES.contains(segment.toString())) {
                return true;
            }
        }
        return false;
    }
}
