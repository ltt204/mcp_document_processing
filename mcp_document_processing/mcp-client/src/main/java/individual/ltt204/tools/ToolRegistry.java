package individual.ltt204.tools;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ToolRegistry {
    private static volatile ToolRegistry instance;
    private static volatile Map<String, ParserTool> tools;

    ToolRegistry() {
        // Private constructor to prevent instantiation
    }

    public static ToolRegistry getInstance() {
        if (instance == null) {
            synchronized (ToolRegistry.class) {
                if (instance == null) {
                    instance = new ToolRegistry();
                    tools = new HashMap<>();
                }
            }
        }
        return instance;
    }

    public void registerTool(String name, ParserTool tool) {
        tools.put(name, tool);
    }

    public ParserTool getTool(String name) {
        return tools.get(name);
    }

    public List<String> getToolNames() {
        return new ArrayList<>(tools.keySet());
    }

    public ParserTool getToolByFileExtension(String filePath) throws IllegalArgumentException {
        if (filePath == null || filePath.isEmpty()) {
            throw new IllegalArgumentException("Document path is null or empty");
        }

        String extension = getFileExtension(filePath);
        for (ParserTool tool : tools.values()) {
            if (tool.isSupportedExtension(extension)) {
                return tool;
            }
        }
        throw new IllegalArgumentException("No tool registered for file extension: " + extension);
    }

    public int getToolTimeout(String filePath) throws IllegalArgumentException {
        ParserTool tool = getToolByFileExtension(filePath);
        if (tool != null) {
            return tool.getTimeout();
        }
        throw new IllegalArgumentException("No tool registered with name: " + filePath);
    }

    public void clear() {
        tools.clear();
    }

    private String getFileExtension(String filePath) throws IllegalArgumentException {
        int lastDotIndex = filePath.lastIndexOf('.');
        if (lastDotIndex > 0) {
            return filePath.substring(lastDotIndex + 1);
        }
        return "";
    }
}
