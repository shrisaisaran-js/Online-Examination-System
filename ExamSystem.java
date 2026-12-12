import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Online Examination System (Java Swing)
 *
 * Screens (CardLayout): LOGIN -> PROFILE -> EXAM -> RESULT -> (logout) LOGIN
 *
 * Compile:  javac ExamSystem.java
 * Run:      java ExamSystem
 *
 * Demo accounts:  student1 / pass123    student2 / abc456
 */
public class ExamSystem extends JFrame {

    // ---------- Configuration ----------
    static final int EXAM_MINUTES = 30;                 // change to e.g. 1 to test auto-submit
    static final int EXAM_SECONDS = EXAM_MINUTES * 60;

    // ---------- Model ----------
    static class User {
        final String username;
        String password;
        String displayName;
        User(String u, String p, String d) { username = u; password = p; displayName = d; }
    }

    static class Question {
        final String text;
        final String[] options;
        final int correct; // index 0-3
        Question(String t, int correct, String... opts) { this.text = t; this.options = opts; this.correct = correct; }
    }

    private final Map<String, User> users = new HashMap<>();
    private final List<Question> questions = new ArrayList<>();

    // ---------- Session state ----------
    private User currentUser;
    private int[] answers;            // -1 = unanswered
    private int current;              // current question index
    private int remaining;            // seconds left
    private long startNanos;
    private boolean examActive;
    private javax.swing.Timer countdown;

    // ---------- UI ----------
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);

    // login
    private JTextField loginUser;
    private JPasswordField loginPass;
    private JLabel loginMsg;

    // profile
    private JLabel profileWelcome;
    private JTextField profileName;
    private JPasswordField profileNewPass, profileConfirm;
    private JLabel profileMsg;

    // exam
    private JLabel examWho, examCounter, timerLabel;
    private JTextArea questionArea;
    private JRadioButton[] optionButtons = new JRadioButton[4];
    private ButtonGroup optionGroup = new ButtonGroup();
    private JButton prevBtn, nextBtn, submitBtn;
    private JButton[] navButtons;
    private JPanel navPanel;
    private boolean loadingQuestion; // prevents listener firing while we set selection programmatically

    // result
    private JLabel resultTitle, scoreLabel, timeLabel, summaryLabel;
    private DefaultTableModel resultModel;

    public ExamSystem() {
        super("Online Examination System");
        seedData();

        root.add(buildLoginPanel(), "LOGIN");
        root.add(buildProfilePanel(), "PROFILE");
        root.add(buildExamPanel(), "EXAM");
        root.add(buildResultPanel(), "RESULT");
        setContentPane(root);

        // Session management: intercept the window close button
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { handleWindowClose(); }
        });

        setSize(900, 620);
        setMinimumSize(new Dimension(760, 540));
        setLocationRelativeTo(null);
        showCard("LOGIN");
    }

    // =====================================================================
    // Data
    // =====================================================================
    private void seedData() {
        users.put("student1", new User("student1", "pass123", "Student One"));
        users.put("student2", new User("student2", "abc456", "Student Two"));

        questions.add(new Question("Which keyword is used to inherit a class in Java?", 1,
                "implements", "extends", "inherits", "super"));
        questions.add(new Question("What is the default value of an int instance variable in Java?", 0,
                "0", "null", "undefined", "-1"));
        questions.add(new Question("Which collection does NOT allow duplicate elements?", 2,
                "ArrayList", "LinkedList", "HashSet", "Vector"));
        questions.add(new Question("Which method is the entry point of a Java application?", 3,
                "start()", "run()", "init()", "main()"));
        questions.add(new Question("Which of these is NOT a primitive type in Java?", 2,
                "boolean", "char", "String", "double"));
        questions.add(new Question("What does the 'final' keyword on a variable mean?", 1,
                "It can be overridden", "Its value cannot be reassigned", "It is stored on the heap only", "It is thread-safe"));
        questions.add(new Question("Which Swing class is used to group radio buttons so only one can be selected?", 0,
                "ButtonGroup", "JPanel", "CardLayout", "JList"));
        questions.add(new Question("Which interface must be implemented to create a thread by implementing a task?", 2,
                "Callable only", "Serializable", "Runnable", "Comparable"));
        questions.add(new Question("What is the result of 10 / 3 in Java when both operands are int?", 1,
                "3.33", "3", "4", "3.0"));
        questions.add(new Question("Which exception is thrown when accessing an array index out of range?", 0,
                "ArrayIndexOutOfBoundsException", "NullPointerException", "IllegalStateException", "ClassCastException"));
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    private void showCard(String name) { cards.show(root, name); }

    private static JLabel title(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 24f));
        return l;
    }

    private static String fmt(int totalSeconds) {
        return String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private GridBagConstraints gbc(int x, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x; c.gridy = y;
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        return c;
    }

    // =====================================================================
    // 1. Login screen
    // =====================================================================
    private JPanel buildLoginPanel() {
        JPanel outer = new JPanel(new GridBagLayout());
        JPanel box = new JPanel(new GridBagLayout());
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));

        GridBagConstraints c = gbc(0, 0);
        c.gridwidth = 2;
        box.add(title("Online Examination System"), c);

        c = gbc(0, 1); c.gridwidth = 2;
        JLabel sub = new JLabel("Please log in to continue", SwingConstants.CENTER);
        sub.setForeground(Color.GRAY);
        box.add(sub, c);

        loginUser = new JTextField(18);
        loginPass = new JPasswordField(18);
        box.add(new JLabel("Username:"), gbc(0, 2));
        box.add(loginUser, gbc(1, 2));
        box.add(new JLabel("Password:"), gbc(0, 3));
        box.add(loginPass, gbc(1, 3));

        loginMsg = new JLabel(" ", SwingConstants.CENTER);
        loginMsg.setForeground(new Color(0xB00020));
        c = gbc(0, 4); c.gridwidth = 2;
        box.add(loginMsg, c);

        JButton loginBtn = new JButton("Login");
        c = gbc(0, 5); c.gridwidth = 2;
        box.add(loginBtn, c);

        JLabel hint = new JLabel("Demo: student1 / pass123", SwingConstants.CENTER);
        hint.setForeground(Color.GRAY);
        hint.setFont(hint.getFont().deriveFont(11f));
        c = gbc(0, 6); c.gridwidth = 2;
        box.add(hint, c);

        loginBtn.addActionListener(e -> doLogin());
        loginPass.addActionListener(e -> doLogin());
        loginUser.addActionListener(e -> loginPass.requestFocusInWindow());

        outer.add(box);
        return outer;
    }

    private void doLogin() {
        String u = loginUser.getText().trim();
        String p = new String(loginPass.getPassword());
        User user = users.get(u);
        if (user == null || !user.password.equals(p)) {
            loginMsg.setText("Invalid username or password.");
            loginPass.setText("");
            return;
        }
        currentUser = user;
        loginMsg.setText(" ");
        loginUser.setText("");
        loginPass.setText("");
        refreshProfileForm();
        showCard("PROFILE");
    }

    // =====================================================================
    // 2. Profile update screen
    // =====================================================================
    private JPanel buildProfilePanel() {
        JPanel outer = new JPanel(new GridBagLayout());
        JPanel box = new JPanel(new GridBagLayout());
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));

        profileWelcome = title("Welcome");
        GridBagConstraints c = gbc(0, 0); c.gridwidth = 2;
        box.add(profileWelcome, c);

        c = gbc(0, 1); c.gridwidth = 2;
        JLabel info = new JLabel("<html><div style='text-align:center'>Update your profile (optional), then start the exam.<br>"
                + "You will have " + EXAM_MINUTES + " minutes to answer " + questions.size() + " questions.</div></html>",
                SwingConstants.CENTER);
        box.add(info, c);

        profileName = new JTextField(18);
        profileNewPass = new JPasswordField(18);
        profileConfirm = new JPasswordField(18);
        box.add(new JLabel("Display name:"), gbc(0, 2));
        box.add(profileName, gbc(1, 2));
        box.add(new JLabel("New password:"), gbc(0, 3));
        box.add(profileNewPass, gbc(1, 3));
        box.add(new JLabel("Confirm password:"), gbc(0, 4));
        box.add(profileConfirm, gbc(1, 4));

        c = gbc(0, 5); c.gridwidth = 2;
        JLabel note = new JLabel("Leave password fields blank to keep your current password.", SwingConstants.CENTER);
        note.setForeground(Color.GRAY);
        note.setFont(note.getFont().deriveFont(11f));
        box.add(note, c);

        profileMsg = new JLabel(" ", SwingConstants.CENTER);
        c = gbc(0, 6); c.gridwidth = 2;
        box.add(profileMsg, c);

        JButton save = new JButton("Save Changes");
        JButton start = new JButton("Start Exam");
        JButton back = new JButton("Back to Login");
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        btns.add(back); btns.add(save); btns.add(start);
        c = gbc(0, 7); c.gridwidth = 2;
        box.add(btns, c);

        save.addActionListener(e -> saveProfile());
        start.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(this,
                    "You have " + EXAM_MINUTES + " minutes. The exam is submitted automatically when time runs out.\n"
                            + "Start the exam now?",
                    "Start Exam", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (ok == JOptionPane.OK_OPTION) startExam();
        });
        back.addActionListener(e -> { currentUser = null; showCard("LOGIN"); });

        outer.add(box);
        return outer;
    }

    private void refreshProfileForm() {
        profileWelcome.setText("Welcome, " + currentUser.displayName);
        profileName.setText(currentUser.displayName);
        profileNewPass.setText("");
        profileConfirm.setText("");
        profileMsg.setText(" ");
    }

    private void saveProfile() {
        String name = profileName.getText().trim();
        String p1 = new String(profileNewPass.getPassword());
        String p2 = new String(profileConfirm.getPassword());

        if (name.isEmpty()) { profileError("Display name cannot be empty."); return; }
        if (!p1.isEmpty() || !p2.isEmpty()) {
            if (p1.length() < 4) { profileError("Password must be at least 4 characters."); return; }
            if (!p1.equals(p2)) { profileError("Passwords do not match."); return; }
            currentUser.password = p1;
        }
        currentUser.displayName = name;
        profileWelcome.setText("Welcome, " + name);
        profileNewPass.setText("");
        profileConfirm.setText("");
        profileMsg.setForeground(new Color(0x1B7F3B));
        profileMsg.setText("Profile updated successfully.");
    }

    private void profileError(String msg) {
        profileMsg.setForeground(new Color(0xB00020));
        profileMsg.setText(msg);
    }

    // =====================================================================
    // 3. Exam screen
    // =====================================================================
    private JPanel buildExamPanel() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        // --- header: name, counter, timer (always visible) ---
        JPanel header = new JPanel(new BorderLayout());
        examWho = new JLabel(" ");
        examWho.setFont(examWho.getFont().deriveFont(Font.BOLD, 14f));
        examCounter = new JLabel(" ", SwingConstants.CENTER);
        examCounter.setFont(examCounter.getFont().deriveFont(14f));
        timerLabel = new JLabel("Time left: 00:00", SwingConstants.RIGHT);
        timerLabel.setFont(new Font(Font.MONOSPACED, Font.BOLD, 20));
        header.add(examWho, BorderLayout.WEST);
        header.add(examCounter, BorderLayout.CENTER);
        header.add(timerLabel, BorderLayout.EAST);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(0, 0, 8, 0)));
        p.add(header, BorderLayout.NORTH);

        // --- question + options ---
        JPanel center = new JPanel(new BorderLayout(0, 14));
        questionArea = new JTextArea(3, 40);
        questionArea.setEditable(false);
        questionArea.setLineWrap(true);
        questionArea.setWrapStyleWord(true);
        questionArea.setOpaque(false);
        questionArea.setFont(questionArea.getFont().deriveFont(Font.BOLD, 18f));
        center.add(questionArea, BorderLayout.NORTH);

        JPanel opts = new JPanel(new GridLayout(4, 1, 0, 8));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            JRadioButton rb = new JRadioButton();
            rb.setFont(rb.getFont().deriveFont(15f));
            rb.setFocusPainted(false);
            rb.addActionListener(e -> {
                if (!loadingQuestion) {
                    answers[current] = idx;
                    updateNavColors();
                }
            });
            optionGroup.add(rb);
            optionButtons[i] = rb;
            opts.add(rb);
        }
        center.add(opts, BorderLayout.CENTER);
        p.add(center, BorderLayout.CENTER);

        // --- question navigator (right side) ---
        navPanel = new JPanel(new GridLayout(0, 5, 4, 4));
        JPanel navWrap = new JPanel(new BorderLayout());
        navWrap.setBorder(BorderFactory.createTitledBorder("Questions"));
        navWrap.add(navPanel, BorderLayout.NORTH);
        JLabel legend = new JLabel("<html><small>Green = answered<br>Blue = current</small></html>");
        navWrap.add(legend, BorderLayout.SOUTH);
        navWrap.setPreferredSize(new Dimension(190, 0));
        p.add(navWrap, BorderLayout.EAST);

        // --- bottom buttons ---
        prevBtn = new JButton("\u25C0 Previous");
        nextBtn = new JButton("Next \u25B6");
        submitBtn = new JButton("Submit Exam");
        submitBtn.setBackground(new Color(0xC62828));
        submitBtn.setForeground(Color.WHITE);
        submitBtn.setOpaque(true);
        submitBtn.setBorderPainted(false);

        JPanel bottom = new JPanel(new BorderLayout());
        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftBtns.add(prevBtn); leftBtns.add(nextBtn);
        bottom.add(leftBtns, BorderLayout.WEST);
        bottom.add(submitBtn, BorderLayout.EAST);
        p.add(bottom, BorderLayout.SOUTH);

        prevBtn.addActionListener(e -> goTo(current - 1));
        nextBtn.addActionListener(e -> goTo(current + 1));
        submitBtn.addActionListener(e -> manualSubmit());
        return p;
    }

    private void startExam() {
        answers = new int[questions.size()];
        Arrays.fill(answers, -1);
        current = 0;
        remaining = EXAM_SECONDS;
        startNanos = System.nanoTime();
        examActive = true;

        examWho.setText(currentUser.displayName);

        // build navigator buttons
        navPanel.removeAll();
        navButtons = new JButton[questions.size()];
        for (int i = 0; i < navButtons.length; i++) {
            final int idx = i;
            JButton b = new JButton(String.valueOf(i + 1));
            b.setMargin(new Insets(2, 2, 2, 2));
            b.setFocusPainted(false);
            b.addActionListener(e -> goTo(idx));
            navButtons[i] = b;
            navPanel.add(b);
        }
        navPanel.revalidate();
        navPanel.repaint();

        loadQuestion();
        updateTimerLabel();
        showCard("EXAM");

        // Countdown based on wall-clock so it stays accurate even if a tick is delayed
        if (countdown != null) countdown.stop();
        countdown = new javax.swing.Timer(250, e -> tick());
        countdown.start();
    }

    private void tick() {
        long elapsed = (System.nanoTime() - startNanos) / 1_000_000_000L;
        remaining = (int) Math.max(0, EXAM_SECONDS - elapsed);
        updateTimerLabel();
        if (remaining <= 0) autoSubmit();
    }

    private void updateTimerLabel() {
        timerLabel.setText("Time left: " + fmt(remaining));
        if (remaining <= 60) timerLabel.setForeground(new Color(0xC62828));
        else if (remaining <= 300) timerLabel.setForeground(new Color(0xE65100));
        else timerLabel.setForeground(new Color(0x1B5E20));
    }

    private void goTo(int index) {
        if (index < 0 || index >= questions.size()) return;
        current = index;
        loadQuestion();
    }

    private void loadQuestion() {
        Question q = questions.get(current);
        loadingQuestion = true;
        questionArea.setText("Q" + (current + 1) + ". " + q.text);
        optionGroup.clearSelection();
        for (int i = 0; i < 4; i++) {
            optionButtons[i].setText((char) ('A' + i) + ".  " + q.options[i]);
        }
        if (answers[current] >= 0) optionButtons[answers[current]].setSelected(true);
        loadingQuestion = false;

        examCounter.setText("Question " + (current + 1) + " of " + questions.size());
        prevBtn.setEnabled(current > 0);
        nextBtn.setEnabled(current < questions.size() - 1);
        updateNavColors();
    }

    private void updateNavColors() {
        for (int i = 0; i < navButtons.length; i++) {
            JButton b = navButtons[i];
            b.setOpaque(true);
            if (i == current) { b.setBackground(new Color(0x90CAF9)); }
            else if (answers[i] >= 0) { b.setBackground(new Color(0xA5D6A7)); }
            else { b.setBackground(UIManager.getColor("Button.background")); }
        }
    }

    // ---------- submission ----------
    private void manualSubmit() {
        int unanswered = 0;
        for (int a : answers) if (a < 0) unanswered++;
        String msg = "Are you sure you want to submit your exam?";
        if (unanswered > 0) msg += "\nYou have " + unanswered + " unanswered question(s).";
        int ok = JOptionPane.showConfirmDialog(this, msg, "Confirm Submit",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok == JOptionPane.YES_OPTION && examActive) finishExam(false);
    }

    private void autoSubmit() {
        if (!examActive) return;
        // finish first (stops timer, locks the exam) then tell the student
        finishExam(true);
    }

    private void finishExam(boolean timedOut) {
        if (!examActive) return;
        examActive = false;
        countdown.stop();

        int taken = (int) Math.min(EXAM_SECONDS, (System.nanoTime() - startNanos) / 1_000_000_000L);
        if (timedOut) taken = EXAM_SECONDS;
        buildResult(taken, timedOut);
        showCard("RESULT");

        if (timedOut) {
            JOptionPane.showMessageDialog(this, "Time is up! Your exam has been submitted automatically.",
                    "Time Up", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    // =====================================================================
    // 4. Result screen
    // =====================================================================
    private JPanel buildResultPanel() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        JPanel top = new JPanel(new GridLayout(4, 1, 0, 4));
        resultTitle = title("Exam Result");
        scoreLabel = new JLabel(" ", SwingConstants.CENTER);
        scoreLabel.setFont(scoreLabel.getFont().deriveFont(Font.BOLD, 30f));
        timeLabel = new JLabel(" ", SwingConstants.CENTER);
        timeLabel.setFont(timeLabel.getFont().deriveFont(15f));
        summaryLabel = new JLabel(" ", SwingConstants.CENTER);
        summaryLabel.setFont(summaryLabel.getFont().deriveFont(15f));
        top.add(resultTitle); top.add(scoreLabel); top.add(timeLabel); top.add(summaryLabel);
        p.add(top, BorderLayout.NORTH);

        resultModel = new DefaultTableModel(
                new String[]{"#", "Question", "Your Answer", "Correct Answer", "Result"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(resultModel);
        table.setRowHeight(26);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setMaxWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(320);
        table.getColumnModel().getColumn(4).setMaxWidth(100);
        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                                    boolean focus, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, focus, r, c);
                String s = String.valueOf(v);
                if (!sel) {
                    if (s.equals("Correct")) comp.setForeground(new Color(0x1B7F3B));
                    else if (s.equals("Incorrect")) comp.setForeground(new Color(0xC62828));
                    else comp.setForeground(Color.GRAY);
                }
                setFont(getFont().deriveFont(Font.BOLD));
                return comp;
            }
        });
        p.add(new JScrollPane(table), BorderLayout.CENTER);

        JButton logout = new JButton("Logout");
        logout.addActionListener(e -> logout());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(logout);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void buildResult(int takenSeconds, boolean timedOut) {
        int correct = 0, incorrect = 0, unanswered = 0;
        resultModel.setRowCount(0);

        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            String given = answers[i] < 0 ? "(not answered)" : (char) ('A' + answers[i]) + ". " + q.options[answers[i]];
            String right = (char) ('A' + q.correct) + ". " + q.options[q.correct];
            String status;
            if (answers[i] < 0) { unanswered++; status = "Unanswered"; }
            else if (answers[i] == q.correct) { correct++; status = "Correct"; }
            else { incorrect++; status = "Incorrect"; }
            resultModel.addRow(new Object[]{i + 1, q.text, given, right, status});
        }

        int total = questions.size();
        resultTitle.setText("Exam Result \u2013 " + currentUser.displayName);
        scoreLabel.setText("Score: " + correct + " out of " + total
                + String.format("  (%.0f%%)", 100.0 * correct / total));
        timeLabel.setText("Time taken: " + fmt(takenSeconds) + " of " + fmt(EXAM_SECONDS)
                + (timedOut ? "  (auto-submitted)" : ""));
        summaryLabel.setText("<html><span style='color:#1B7F3B'>Correct: " + correct + "</span> &nbsp;|&nbsp; "
                + "<span style='color:#C62828'>Incorrect: " + incorrect + "</span> &nbsp;|&nbsp; "
                + "<span style='color:gray'>Unanswered: " + unanswered + "</span></html>");
    }

    private void logout() {
        currentUser = null;
        answers = null;
        showCard("LOGIN");
        loginUser.requestFocusInWindow();
    }

    // =====================================================================
    // Session management: window close
    // =====================================================================
    private void handleWindowClose() {
        if (examActive) {
            int ok = JOptionPane.showConfirmDialog(this,
                    "Are you sure you want to quit?\nYour exam is still in progress and your answers will NOT be submitted.",
                    "Quit Exam", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (ok != JOptionPane.YES_OPTION) return;
            countdown.stop();
            examActive = false;
        }
        dispose();
        System.exit(0);
    }

    // =====================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
            catch (Exception ignored) { }
            new ExamSystem().setVisible(true);
        });
    }
}
