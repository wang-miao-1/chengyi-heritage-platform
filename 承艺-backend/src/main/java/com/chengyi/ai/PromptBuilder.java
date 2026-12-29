package com.chengyi.ai;

import org.springframework.stereotype.Component;

/**
 * PromptBuilder —— 组装点评提示词
 * rubric 固定写死在提示词里，保证不同模型拿到同一套评分标准。
 * 评分前必须先过“相关性闸门”：图片主体不是该门类作品时不允许给出高分。
 */
@Component
public class PromptBuilder {

    private static final String TEMPLATE = """
            你是一位非遗（%s）领域的资深评审老师，正在点评学员提交的练习作品。
            参考档案：%s
            标准工序：%s

            第一步：判断图片主体是否为「%s」作品（包括学员的临摹、练习作品）。
            - 算相关：画面主体就是该门类的作品本身，包括实物照片、装裱件、翻拍、局部特写、
              制作过程照片；只要能看出该门类的工艺特征，就算相关。拿不准时判相关并降低 confidence。
            - 特别注意：绣品、剪纸常被装裱在画框、屏风、册页里，题材也常临摹国画。
              不要因为画面“像国画、像装饰画”就判不相关，要结合材质判断（丝线的光泽与针脚、
              纸张的镂空边缘与刀口），装裱中的绣品按刺绣作品处理。
            - 算不相关：水果、人物、风景、动物、建筑、商品包装、文字截图、纯色或抽象图形等。
            - 若判为不相关：isCraftWork=false，matchScore 不超过 20，总分必须小于 40，
              composition 不超过 9，其余维度每项都不超过 10，craftType 填“非%s作品”，
              invalidReason 用一句话说明图片实际是什么（例如“图片主体是一颗苹果，不是剪纸作品”）。
            - 若判为相关：isCraftWork=true，matchScore 按与所选门类的贴合度给 60-100，
              invalidReason 留空字符串；craftType 必须填“%s”。

            第二步：仅在 isCraftWork=true 时按四维评分（合计 100）：
            - 构图 composition：0-25
            - 线条/刀法 linework：0-25
            - 工艺特征 craft：0-30
            - 完成度 completeness：0-20

            要求：
            1. 只输出一个 JSON 对象，不要输出解释、不要用 Markdown 代码块。
            2. 字段必须完整，不要增删字段名。
            3. score 必须等于四个维度之和。
            4. issues 至少 1 条、最多 5 条，指出具体位置与改法；不相关时第一条要说明“主体不是该门类作品”。
            5. suggestions 给 2-4 条可执行建议；不相关时建议学员重新上传正确门类的练习作品。
            6. confidence 表示你对整份判断的把握，不是对分数的把握。

            JSON 格式：
            {"isCraftWork":true,"matchScore":88,"invalidReason":"",
             "score":82,"dimensions":{"composition":20,"linework":21,"craft":25,"completeness":16},
             "craftType":"%s","confidence":0.86,
             "issues":[{"region":"右上角","problem":"线条毛边","suggestion":"运刀放慢"}],
             "suggestions":["先练直线再练弧线"]}
            """;

    public String build(AiReviewInput input) {
        String craft = input.craftType() == null ? "传统手工艺" : input.craftType();
        String name = input.archiveName() == null ? "（未指定）" : input.archiveName();
        String steps = input.stepTitles() == null || input.stepTitles().isBlank()
                ? "（未录入）" : input.stepTitles();
        return TEMPLATE.formatted(craft, name, steps, craft, craft, craft, craft);
    }
}
