package xyz.power.session;

import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class WorkspaceState {
    private final Set<Path> readFiles = ConcurrentHashMap.newKeySet();
    public void markRead(Path path) {
        readFiles.add(normalize(path));
    }
    public boolean hasRead(Path path) {
        return readFiles.contains(normalize(path));
    }
    public static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
