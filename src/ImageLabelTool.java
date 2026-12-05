import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ImageLabelTool extends JFrame {
    private final List<File> imageFiles = new ArrayList<>();
    private int currentIndex = 0;
    private LabelFile labels;

    private JLabel imageLabel;
    private JLabel statusLabel;
    private final TimeInputPanel timeInputs;

    public ImageLabelTool() {
        setTitle("图片倒计时标注工具");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // 1. 顶部状态栏
        statusLabel = new JLabel("请选择文件夹...", SwingConstants.CENTER);
        statusLabel.setFont(new Font("微软雅黑", Font.BOLD, 16));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(statusLabel, BorderLayout.NORTH);

        // 2. 中间图片展示区
        imageLabel = new JLabel("", SwingConstants.CENTER);
        JScrollPane scrollPane = new JScrollPane(imageLabel);
        add(scrollPane, BorderLayout.CENTER);

        // 3. 底部操作区
        timeInputs = new TimeInputPanel(this::processInputAndNext);
        add(timeInputs, BorderLayout.SOUTH);

        // 启动时选择文件夹
        SwingUtilities.invokeLater(this::selectFolderAndStart);
    }

    /**
     * 弹出文件夹选择器并初始化数据
     */
    private void selectFolderAndStart() {
        JFileChooser folderChooser = new JFileChooser();
        folderChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        folderChooser.setDialogTitle("请选择包含图片的文件夹");

        if (folderChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selectedDir = folderChooser.getSelectedFile();

            // 读取文件列表并过滤
            File[] files = selectedDir.listFiles();
            if (files != null) {
                // 过滤只保留 .png (忽略大小写)，并根据文件名排序
                Arrays.stream(files)
                        .filter(f -> f.isFile() && f.getName().toLowerCase().endsWith(".png"))
                        .sorted(Comparator.comparing(File::getName))
                        .forEach(imageFiles::add);
            }

            if (imageFiles.isEmpty()) {
                JOptionPane.showMessageDialog(this, "该文件夹下没有找到 PNG 图片！", "警告", JOptionPane.WARNING_MESSAGE);
                System.exit(0);
            }

            try {
                labels = new LabelFile(selectedDir.toPath().resolve("labels.csv"));
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, "读取或创建 labels.csv 失败: " + e.getMessage(),
                        "错误", JOptionPane.ERROR_MESSAGE);
                dispose();
                return;
            }

            showCurrentImage();
        } else {
            System.exit(0);
        }
    }

    /**
     * 显示当前索引的图片
     */
    private void showCurrentImage() {
        currentIndex = labels.nextUnlabeledIndex(imageFiles, currentIndex);
        if (currentIndex >= imageFiles.size()) {
            // 所有图片标注完毕
            imageLabel.setIcon(null);
            imageLabel.setText("全部标注完成！");
            statusLabel.setText("完成！共处理 " + imageFiles.size() + " 张图片。");
            timeInputs.setInputEnabled(false);
            return;
        }

        File currentFile = imageFiles.get(currentIndex);
        statusLabel.setText(String.format("当前进度: [%d / %d]  ---  文件名: %s",
                currentIndex + 1, imageFiles.size(), currentFile.getName()));

        // 加载并自适应缩放图片
        ImageIcon icon = new ImageIcon(currentFile.getAbsolutePath());
        Image img = icon.getImage();

        // 根据窗口大小等比例缩放
        int maxWidth = 760;
        int maxHeight = 400;
        double ratio = Math.min((double) maxWidth / img.getWidth(null), (double) maxHeight / img.getHeight(null));
        int newWidth = (int) (img.getWidth(null) * ratio);
        int newHeight = (int) (img.getHeight(null) * ratio);

        Image scaledImg = img.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH);
        imageLabel.setIcon(new ImageIcon(scaledImg));

        timeInputs.prepareNextImage();
    }

    /**
     * 处理用户输入，写入 CSV，切下一张
     */
    private void processInputAndNext() {
        if (labels == null || currentIndex >= imageFiles.size()) {
            return;
        }
        String formattedTime;
        try {
            formattedTime = timeInputs.readTime();
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "输入提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        File currentFile = imageFiles.get(currentIndex);

        try {
            labels.append(currentFile.getName(), formattedTime);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "写入 CSV 失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        showCurrentImage();
    }

    private static final class TimeInputPanel extends JPanel {
        private final JRadioButton normalMode = new JRadioButton("正常模式", true);
        private final JRadioButton quickMode = new JRadioButton("便捷模式");
        private final CardLayout inputLayout = new CardLayout();
        private final JPanel inputCards = new JPanel(inputLayout);
        private final JTextField timeField = new JTextField(8);
        private final JTextField minutesField = new JTextField(3);
        private final JTextField secondsField = new JTextField(3);
        private final JButton saveButton = new JButton("保存并下一张");

        private TimeInputPanel(Runnable submit) {
            Font controlFont = new Font("微软雅黑", Font.PLAIN, 14);
            Font inputFont = new Font("微软雅黑", Font.BOLD, 16);
            normalMode.setFont(controlFont);
            quickMode.setFont(controlFont);
            saveButton.setFont(controlFont);
            timeField.setFont(inputFont);
            minutesField.setFont(inputFont);
            secondsField.setFont(inputFont);

            ButtonGroup modes = new ButtonGroup();
            modes.add(normalMode);
            modes.add(quickMode);
            add(normalMode);
            add(quickMode);

            JPanel normalInputs = new JPanel();
            addTimeField(normalInputs, "时间（如 0122）", timeField, controlFont);
            JPanel quickInputs = new JPanel();
            addTimeField(quickInputs, "分钟", minutesField, controlFont);
            addTimeField(quickInputs, "秒数", secondsField, controlFont);
            inputCards.add(normalInputs, "normal");
            inputCards.add(quickInputs, "quick");
            add(inputCards);
            add(saveButton);

            timeField.addActionListener(e -> submit.run());
            secondsField.addActionListener(e -> submit.run());
            minutesField.addActionListener(e -> {
                if (secondsField.getText().isBlank()) {
                    secondsField.requestFocusInWindow();
                } else {
                    submit.run();
                }
            });
            saveButton.addActionListener(e -> submit.run());
            quickMode.addItemListener(e -> updateMode());
            setInputEnabled(false);
        }

        private static void addTimeField(JPanel panel, String text, JTextField field, Font font) {
            JLabel label = new JLabel(text);
            label.setFont(font);
            label.setLabelFor(field);
            panel.add(label);
            panel.add(field);
        }

        private void setInputEnabled(boolean enabled) {
            normalMode.setEnabled(enabled);
            quickMode.setEnabled(enabled);
            saveButton.setEnabled(enabled);
            updateMode();
        }

        private void updateMode() {
            boolean quick = quickMode.isSelected();
            boolean enabled = saveButton.isEnabled();
            inputLayout.show(inputCards, quick ? "quick" : "normal");
            timeField.setEnabled(enabled && !quick);
            minutesField.setEnabled(enabled && quick);
            secondsField.setEnabled(enabled && quick);
            if (enabled) {
                JTextField focusField = timeField;
                if (quick) {
                    focusField = minutesField.getText().isBlank() ? minutesField : secondsField;
                }
                focusField.requestFocusInWindow();
            }
        }

        private void prepareNextImage() {
            timeField.setText("");
            secondsField.setText("");
            setInputEnabled(true);
        }

        private String readTime() {
            if (quickMode.isSelected()) {
                String minutes = minutesField.getText().trim();
                String seconds = secondsField.getText().trim();
                if (!minutes.matches("[0-9]{1,2}")) {
                    throw new IllegalArgumentException("请输入 00 到 99 之间的分钟数。");
                }
                if (!seconds.matches("[0-5]?[0-9]")) {
                    throw new IllegalArgumentException("请输入 00 到 59 之间的秒数。");
                }
                return "0".repeat(2 - minutes.length()) + minutes + ":"
                        + "0".repeat(2 - seconds.length()) + seconds;
            }

            String input = timeField.getText().trim().replace(":", "");
            if (!input.matches("[0-9]{1,4}")) {
                throw new IllegalArgumentException("请输入类似 0122 的四位数字。");
            }
            input = "0".repeat(4 - input.length()) + input;
            return input.substring(0, 2) + ":" + input.substring(2, 4);
        }
    }

    private static final class LabelFile {
        private static final String HEADER = "filename,label\n";

        private final Path path;
        private final Set<String> labeledNames = new HashSet<>();
        private boolean needsLineBreak;

        private LabelFile(Path path) throws IOException {
            this.path = path;
            String contents;
            try {
                contents = Files.readString(path, StandardCharsets.UTF_8);
            } catch (NoSuchFileException e) {
                Files.writeString(path, HEADER, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                return;
            }
            if (contents.startsWith("\uFEFF")) {
                contents = contents.substring(1);
            }
            if (contents.isEmpty()) {
                Files.writeString(path, HEADER, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
                return;
            }

            needsLineBreak = !contents.endsWith("\n") && !contents.endsWith("\r");
            contents.lines().forEach(line -> {
                // 旧版直接写入文件名，含逗号时仍可通过最后一个分隔符恢复。
                int separator = line.lastIndexOf(',');
                if (separator <= 0 || !line.substring(separator + 1).matches("[0-9]{2}:[0-9]{2}")) {
                    return;
                }
                String filename = line.substring(0, separator);
                if (filename.length() >= 2 && filename.startsWith("\"") && filename.endsWith("\"")) {
                    filename = filename.substring(1, filename.length() - 1).replace("\"\"", "\"");
                }
                labeledNames.add(filename);
            });
        }

        private int nextUnlabeledIndex(List<File> images, int index) {
            while (index < images.size() && labeledNames.contains(images.get(index).getName())) {
                index++;
            }
            return index;
        }

        private void append(String filename, String label) throws IOException {
            String csvName = filename;
            if (filename.indexOf(',') >= 0 || filename.indexOf('"') >= 0) {
                csvName = "\"" + filename.replace("\"", "\"\"") + "\"";
            }
            String row = (needsLineBreak ? "\n" : "") + csvName + "," + label + "\n";
            Files.writeString(path, row, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            needsLineBreak = false;
            labeledNames.add(filename);
        }
    }

    public static void main(String[] args) {
        // 设置外观为系统默认外观
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 启动 GUI
        SwingUtilities.invokeLater(() -> {
            ImageLabelTool tool = new ImageLabelTool();
            tool.setLocationRelativeTo(null); // 居中显示
            tool.setVisible(true);
        });
    }
}
