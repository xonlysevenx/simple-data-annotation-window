import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FileNameExtractor {

    public static void main(String[] args) {
        // 1. 获取用户输入的文件夹路径
        Scanner scanner = new Scanner(System.in);
        System.out.print("请输入目标文件夹的绝对路径: ");
        String folderPathStr = scanner.nextLine().trim();

        Path dirPath = Paths.get(folderPathStr);

        // 2. 校验路径是否合法
        if (!Files.exists(dirPath) || !Files.isDirectory(dirPath)) {
            System.err.println("错误：输入的路径不存在，或者不是一个文件夹！");
            return;
        }

        // 3. 将 CSV 输出到目标文件夹
        Path outputPath = dirPath.resolve("file_list.csv");

        // 4. 遍历文件夹并提取文件名
        try (Stream<Path> paths = Files.list(dirPath)) { // 注意：Files.list 只遍历当前层，不会进入子文件夹
            List<String> fileNames = paths
                    .filter(Files::isRegularFile) // 过滤掉文件夹，只要文件
                    .filter(path -> !path.equals(outputPath))
                    .map(path -> path.getFileName().toString()) // 只获取文件名，而不是绝对路径
                    .sorted()
                    .collect(Collectors.toList());

            // 5. 拼接输出内容
            StringBuilder sb = new StringBuilder();
            sb.append("filename\n"); // 第一行固定为 filename
            for (String name : fileNames) {
                if (name.contains(",") || name.contains("\"") || name.contains("\r") || name.contains("\n")) {
                    name = "\"" + name.replace("\"", "\"\"") + "\"";
                }
                sb.append(name).append('\n');
            }

            // 6. 写入 CSV 文件
            Files.writeString(outputPath, sb.toString());
            System.out.println("成功！共找到 " + fileNames.size() + " 个文件，列表已写入: " + outputPath.toAbsolutePath());

        } catch (IOException e) {
            System.err.println("读取或写入文件时发生错误: " + e.getMessage());
        } finally {
            scanner.close();
        }
    }
}
