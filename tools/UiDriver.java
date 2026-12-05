import java.awt.Robot;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class UiDriver {
    static final Map<String, Integer> KEYS = new HashMap<>();
    static {
        KEYS.put("Up", KeyEvent.VK_UP);
        KEYS.put("Down", KeyEvent.VK_DOWN);
        KEYS.put("Left", KeyEvent.VK_LEFT);
        KEYS.put("Right", KeyEvent.VK_RIGHT);
        KEYS.put("Enter", KeyEvent.VK_ENTER);
        KEYS.put("Esc", KeyEvent.VK_ESCAPE);
        KEYS.put("Back", KeyEvent.VK_BACK_SPACE);
    }

    public static void main(String[] args) throws Exception {
        Robot robot = new Robot();
        for (int i = 0; i < args.length; i++) {
            String cmd = args[i];
            if (cmd.equals("shot")) {
                File out = new File(args[++i]);
                Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
                ImageIO.write(robot.createScreenCapture(screen), "png", out);
                System.out.println("saved " + out);
            } else if (cmd.equals("key")) {
                int code = KEYS.get(args[++i]);
                robot.keyPress(code);
                robot.keyRelease(code);
                System.out.println("key " + args[i]);
            } else if (cmd.equals("click")) {
                int x = Integer.parseInt(args[++i]);
                int y = Integer.parseInt(args[++i]);
                robot.mouseMove(x, y);
                Thread.sleep(300);
                robot.mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                robot.mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
                System.out.println("click " + x + "," + y);
            } else if (cmd.equals("type")) {
                String text = args[++i];
                for (char ch : text.toCharArray()) {
                    int code = KeyEvent.getExtendedKeyCodeForChar(ch);
                    boolean shift = Character.isUpperCase(ch) || "~!@#$%^&*()_+{}|:\"<>?".indexOf(ch) >= 0;
                    if (shift) robot.keyPress(KeyEvent.VK_SHIFT);
                    robot.keyPress(code);
                    robot.keyRelease(code);
                    if (shift) robot.keyRelease(KeyEvent.VK_SHIFT);
                    Thread.sleep(90);
                }
                System.out.println("type " + text);
            } else if (cmd.equals("sleep")) {
                Thread.sleep(Long.parseLong(args[++i]) * 1000);
            }
        }
    }
}
