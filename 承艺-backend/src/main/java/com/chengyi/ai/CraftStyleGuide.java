package com.chengyi.ai;

import java.util.List;
import java.util.regex.Pattern;

/**
 * CraftStyleGuide —— 根据用户提示词识别非遗门类，生成对应工艺风格约束。
 * 修复“所有生纹都被强制成剪纸”的问题：只有提示词明确提到剪纸（或选择了剪纸档案）时，
 * 才套用剪纸风格与二值化后处理；其他门类各自走对应的工艺描述。
 */
public final class CraftStyleGuide {

    public enum CraftType {
        PAPER_CUT("剪纸"),
        EMBROIDERY("刺绣"),
        PORCELAIN("陶瓷"),
        PAINTING("绘画"),
        SCULPTURE("雕刻"),
        LACQUER("漆艺"),
        DYEING("染织"),
        SHADOW_PUPPET("皮影"),
        NEW_YEAR_PRINT("年画"),
        KITE("风筝"),
        OPERA_MASK("脸谱"),
        DOUGH_MODELING("面塑"),
        MOVABLE_TYPE("活字印刷"),
        GENERAL("通用");

        private final String label;

        CraftType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** 生成风格信息：正面工艺描述、负向词（仅 Horde 支持）、是否做剪纸二值化后处理。 */
    public static final class Style {
        public final CraftType type;
        public final String positive;
        public final String negative;
        public final boolean flatten;

        public Style(CraftType type, String positive, String negative, boolean flatten) {
            this.type = type;
            this.positive = positive;
            this.negative = negative;
            this.flatten = flatten;
        }
    }

    private static final record Rule(CraftType type, List<String> cn, List<String> en) {
    }

    /** 识别顺序很重要：更具体的门类（剪纸、刺绣、陶瓷）放在前面，避免被泛化词误命中。 */
    private static final List<Rule> RULES = List.of(
            new Rule(CraftType.PAPER_CUT,
                    List.of("剪纸", "刻纸", "窗花", "剪刻", "纸艺"),
                    List.of("paper.?cut", "papercut", "paper cutting")),
            new Rule(CraftType.EMBROIDERY,
                    List.of("刺绣", "绣花", "蜀绣", "苏绣", "湘绣", "粤绣", "十字绣", "缂丝", "织锦", "绣花针"),
                    List.of("embroider", "silk stitch", "cross.?stitch")),
            new Rule(CraftType.PORCELAIN,
                    List.of("陶瓷", "瓷器", "青花瓷", "釉", "瓷瓶", "瓷碗", "瓷盘", "陶艺", "瓷"),
                    List.of("porcelain", "ceramic", "china ware", "glaze")),
            new Rule(CraftType.LACQUER,
                    List.of("漆艺", "漆器", "大漆", "漆画", "脱胎"),
                    List.of("lacquer")),
            new Rule(CraftType.DYEING,
                    List.of("扎染", "蜡染", "蓝染", "印染", "扎花", "蓝印花布"),
                    List.of("tie.?dye", "batik", "indigo dye")),
            new Rule(CraftType.SHADOW_PUPPET,
                    List.of("皮影", "影戏", "影子戏"),
                    List.of("shadow puppet", "shadow play")),
            new Rule(CraftType.NEW_YEAR_PRINT,
                    List.of("年画", "门神画", "木版年画", "版画"),
                    List.of("new year print", "woodblock print")),
            new Rule(CraftType.KITE,
                    List.of("风筝", "纸鸢"),
                    List.of("kite")),
            new Rule(CraftType.OPERA_MASK,
                    List.of("脸谱", "京剧脸谱", "面具"),
                    List.of("opera mask", "painted face")),
            new Rule(CraftType.DOUGH_MODELING,
                    List.of("面塑", "捏面人", "面人"),
                    List.of("dough figurine", "dough modeling")),
            new Rule(CraftType.MOVABLE_TYPE,
                    List.of("活字", "活字印刷", "雕版", "木刻印刷"),
                    List.of("movable type", "letterpress", "woodblock")),
            new Rule(CraftType.SCULPTURE,
                    List.of("木雕", "石雕", "玉雕", "核雕", "竹雕", "砖雕", "泥塑", "雕塑", "雕刻"),
                    List.of("wood carving", "stone carving", "jade carving", "sculpture", "carving")),
            new Rule(CraftType.PAINTING,
                    List.of("国画", "水墨", "水墨画", "工笔", "丹青", "山水画", "花鸟画", "绘画", "水彩", "油画"),
                    List.of("ink painting", "chinese painting", "watercolor", "gouache"))
    );

    private static final String COMMON_NEGATIVE = "text, watermark, signature, logo, blurry, low quality, "
            + "multiple objects, cropped, frame, border, photo of a person";

    private CraftStyleGuide() {
    }

    /** 从用户原始提示词中识别门类；找不到时返回通用风格。 */
    public static Style detect(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return generalStyle();
        }
        String text = prompt.toLowerCase();
        for (Rule rule : RULES) {
            for (String keyword : rule.cn()) {
                if (text.contains(keyword.toLowerCase())) {
                    return styleFor(rule.type());
                }
            }
            for (String regex : rule.en()) {
                if (Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(text).find()) {
                    return styleFor(rule.type());
                }
            }
        }
        return generalStyle();
    }

    /** 把识别到的工艺风格与英文主体描述组合成完整生纹提示词。 */
    public static String buildPrompt(Style style, String subject) {
        String base = subject == null || subject.isBlank() ? "a traditional craft pattern" : subject.trim();
        return style.positive + " " + base + ", single dominant subject, centered, high quality, detailed.";
    }

    /** 根据档案门类标签匹配对应风格；未匹配则返回通用风格。 */
    public static Style fromLabel(String craftType) {
        if (craftType == null || craftType.isBlank()) {
            return generalStyle();
        }
        String text = craftType.trim().toLowerCase();
        for (Rule rule : RULES) {
            if (rule.type().label().toLowerCase().contains(text) || text.contains(rule.type().label().toLowerCase())) {
                return styleFor(rule.type());
            }
            for (String keyword : rule.cn()) {
                if (text.contains(keyword.toLowerCase())) {
                    return styleFor(rule.type());
                }
            }
        }
        return generalStyle();
    }

    /** 用于非非遗提示词的引导文案，列出当前支持的门类。 */
    public static String supportedCraftsText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < CraftType.values().length; i++) {
            CraftType type = CraftType.values()[i];
            if (type == CraftType.GENERAL) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("、");
            }
            sb.append(type.label());
        }
        return sb.toString();
    }

    private static Style generalStyle() {
        return new Style(CraftType.GENERAL,
                "Traditional Chinese intangible cultural heritage craft artwork showing",
                COMMON_NEGATIVE,
                false);
    }

    private static Style styleFor(CraftType type) {
        return switch (type) {
            case PAPER_CUT -> new Style(type,
                    "Chinese paper cutting of",
                    COMMON_NEGATIVE + ", 3d render, photograph, realistic, glossy, plastic, shadow, gradient, lighting, mandala, flower wreath, plate, vase",
                    true);
            case EMBROIDERY -> new Style(type,
                    "Chinese embroidery of, silk threads stitched on fabric, visible textured stitches, close-up of embroidered motif, traditional folk textile craft",
                    COMMON_NEGATIVE + ", 3d render, plastic",
                    false);
            case PORCELAIN -> new Style(type,
                    "Chinese porcelain of, hand-painted ceramic glaze, smooth glazed surface, traditional blue and white or colorful decoration, craft object",
                    COMMON_NEGATIVE + ", broken, cracked",
                    false);
            case PAINTING -> new Style(type,
                    "Chinese ink painting of, brush strokes on rice paper, traditional ink wash style, expressive brushwork, minimal background",
                    COMMON_NEGATIVE,
                    false);
            case SCULPTURE -> new Style(type,
                    "carved craft sculpture of, wood or stone carving texture, detailed craftsmanship, traditional carving, solid material",
                    COMMON_NEGATIVE + ", flat, 2d",
                    false);
            case LACQUER -> new Style(type,
                    "Chinese lacquerware of, glossy lacquered surface, traditional lacquer craft, rich red or black lacquer",
                    COMMON_NEGATIVE,
                    false);
            case DYEING -> new Style(type,
                    "tie-dye textile pattern of, indigo blue and white dyed fabric, traditional resist-dyeing craft, wrinkled cloth texture",
                    COMMON_NEGATIVE,
                    false);
            case SHADOW_PUPPET -> new Style(type,
                    "Chinese shadow puppet of, leather cut-out silhouette, articulated puppet figure, traditional shadow play craft",
                    COMMON_NEGATIVE + ", 3d, realistic face",
                    false);
            case NEW_YEAR_PRINT -> new Style(type,
                    "Chinese New Year woodblock print of, bold vivid colors, folk art style, traditional festive print",
                    COMMON_NEGATIVE,
                    false);
            case KITE -> new Style(type,
                    "Chinese traditional kite of, painted silk or paper kite with bamboo frame, folk art decoration, flying shape",
                    COMMON_NEGATIVE,
                    false);
            case OPERA_MASK -> new Style(type,
                    "Chinese opera painted face mask of, bold colorful facial makeup, traditional opera mask design",
                    COMMON_NEGATIVE + ", realistic face",
                    false);
            case DOUGH_MODELING -> new Style(type,
                    "dough modeling figurine of, colorful flour dough craft, hand-sculpted folk dough art",
                    COMMON_NEGATIVE + ", real person",
                    false);
            case MOVABLE_TYPE -> new Style(type,
                    "movable type print of, carved wooden printing blocks, ink impression on paper, traditional letterpress craft",
                    COMMON_NEGATIVE,
                    false);
            case GENERAL -> generalStyle();
        };
    }
}
