package healthcare.auth;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.FontUIResource;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.util.Enumeration;

/**
 * 화면 공통 스타일: 모든 화면(boundary)이 함께 쓰는 글꼴·색상·버튼 모양.
 *
 * <p>화면마다 모양이 달라지지 않도록 값을 한 곳에 모아 둔다.</p>
 */
public final class ViewStyle {

    /** 기본 글꼴 이름. */
    public static final String FONT_NAME = "맑은 고딕";
    /** 본문 글꼴(14pt). */
    public static final Font FONT_BODY = new Font(FONT_NAME, Font.PLAIN, 14);
    /** 굵은 본문 글꼴(14pt). */
    public static final Font FONT_BOLD = new Font(FONT_NAME, Font.BOLD, 14);
    /** 구역 제목 글꼴(17pt). */
    public static final Font FONT_SECTION = new Font(FONT_NAME, Font.BOLD, 17);
    /** 화면 제목 글꼴(26pt). */
    public static final Font FONT_TITLE = new Font(FONT_NAME, Font.BOLD, 26);
    /** 판정 상태 글꼴(24pt). */
    public static final Font FONT_STATUS = new Font(FONT_NAME, Font.BOLD, 24);

    /** 화면 바탕색 #F4F6F9. */
    public static final Color BACKGROUND = new Color(0xF4, 0xF6, 0xF9);
    /** 카드(구역) 바탕색 #FFFFFF. */
    public static final Color SURFACE = Color.WHITE;
    /** 테두리 색 #D0D7DE. */
    public static final Color BORDER = new Color(0xD0, 0xD7, 0xDE);
    /** 기본 글자색 #1F2937. */
    public static final Color TEXT = new Color(0x1F, 0x29, 0x37);
    /** 보조 글자색 #6B7280. */
    public static final Color TEXT_MUTED = new Color(0x6B, 0x72, 0x80);
    /** 주요 버튼·강조색 #2563EB. */
    public static final Color PRIMARY = new Color(0x25, 0x63, 0xEB);
    /** 성공·기준 적합 색 #2EA043. */
    public static final Color SUCCESS = new Color(0x2E, 0xA0, 0x43);
    /** 교정 필요 색 #F08C00. */
    public static final Color WARNING = new Color(0xF0, 0x8C, 0x00);
    /** 판정 불가·미확인 색 #9AA0A6. */
    public static final Color NEUTRAL = new Color(0x9A, 0xA0, 0xA6);
    /** 오류 색 #D92D20. */
    public static final Color ERROR = new Color(0xD9, 0x2D, 0x20);

    private ViewStyle() {
    }

    /**
     * 모든 Swing 구성요소의 기본 글꼴을 맑은 고딕으로 바꾼다. 화면을 만들기 전에 한 번 호출한다.
     */
    public static void applyDefaults() {
        FontUIResource font = new FontUIResource(FONT_BODY);
        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object key = keys.nextElement();
            if (UIManager.get(key) instanceof FontUIResource) {
                UIManager.put(key, font);
            }
        }
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", SURFACE);
    }

    /**
     * 주요 동작 버튼(파란 바탕, 흰 글자)을 만든다.
     *
     * @param text 버튼 글자
     * @param name 구성요소 이름(화면 설계의 식별자)
     * @return 버튼
     */
    public static JButton primaryButton(String text, String name) {
        JButton button = flatButton(text, name);
        button.setBackground(PRIMARY);
        button.setForeground(Color.WHITE);
        button.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        return button;
    }

    /**
     * 보조 동작 버튼(흰 바탕, 테두리)을 만든다.
     *
     * @param text 버튼 글자
     * @param name 구성요소 이름
     * @return 버튼
     */
    public static JButton secondaryButton(String text, String name) {
        JButton button = flatButton(text, name);
        button.setBackground(SURFACE);
        button.setForeground(TEXT);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(8, 17, 8, 17)));
        return button;
    }

    private static JButton flatButton(String text, String name) {
        JButton button = new JButton(text);
        button.setName(name);
        button.setFont(FONT_BOLD);
        button.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    /**
     * 이름과 글꼴·색이 지정된 레이블을 만든다.
     *
     * @param text  글자
     * @param name  구성요소 이름(없으면 null)
     * @param font  글꼴
     * @param color 글자색
     * @return 레이블
     */
    public static JLabel label(String text, String name, Font font, Color color) {
        JLabel label = new JLabel(text);
        if (name != null) {
            label.setName(name);
        }
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    /**
     * 안내·오류 문구용 레이블을 만든다. 문구가 길면 두 줄까지 자동으로 줄을 바꿔 보여 준다.
     *
     * @param text  처음에 보여 줄 문구
     * @param name  구성요소 이름
     * @param color 글자색
     * @return 레이블
     */
    public static JLabel messageLabel(String text, String name, Color color) {
        JLabel label = new JLabel() {
            private static final long serialVersionUID = 1L;

            @Override
            public void setText(String message) {
                super.setText(toHtml(message));
            }
        };
        label.setName(name);
        label.setFont(FONT_BODY);
        label.setForeground(color);
        label.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        label.setText(text);
        label.setPreferredSize(new java.awt.Dimension(100, 42));
        return label;
    }

    private static String toHtml(String message) {
        if (message == null || message.trim().isEmpty()) {
            return " ";
        }
        return "<html>" + message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\n", "<br>") + "</html>";
    }

    /**
     * 카드(구역) 모양의 테두리를 돌려준다.
     *
     * @param padding 안쪽 여백(px)
     * @return 테두리
     */
    public static Border cardBorder(int padding) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    /**
     * 입력란에 공통 테두리와 글꼴을 적용한다.
     *
     * @param field 입력 구성요소
     * @param name  구성요소 이름
     */
    public static void styleField(JComponent field, String name) {
        field.setName(name);
        field.setFont(FONT_BODY);
        field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(7, 9, 7, 9)));
    }
}
