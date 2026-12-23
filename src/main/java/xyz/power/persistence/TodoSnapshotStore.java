package xyz.power.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import xyz.power.session.TodoItem;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.file.StandardOpenOption.*;

public class TodoSnapshotStore {
    private final Path snapshotFile;     // <projectDir>/<sessionId>.todos.json；null 时读写为空操作
    private final ObjectMapper json;

    public TodoSnapshotStore(Path snapshotFile) {
        this.snapshotFile = snapshotFile;
        this.json = new ObjectMapper();
    }
    public static TodoSnapshotStore disabled() {
        return new TodoSnapshotStore(null);
    }
    public synchronized void write(List<TodoItem> todos) {
        if (snapshotFile == null) {
            return;
        }
        try{
            Files.createDirectories(snapshotFile.getParent());
            Files.writeString(snapshotFile, json.writeValueAsString(todos), CREATE, WRITE, TRUNCATE_EXISTING);

        } catch (IOException | RuntimeException e) {
            System.err.println("写入待办快照失败（已忽略）：" + e.getMessage());
        }
    }
    public List<TodoItem> read() {
        if(snapshotFile == null || !Files.exists(snapshotFile)) {
            return List.of();
        }
        try{
            return json.readValue(Files.readString(snapshotFile), new TypeReference<List<TodoItem>>() {});
        } catch (Exception e) {
            System.err.println("读取待办快照失败（已忽略）：" + e.getMessage());
            return List.of();
        }
    }
}
