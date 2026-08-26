package com.cfst.mobile;

import java.util.HashMap;
import java.util.Map;

/** IATA 机场三字码 → 中文地名（https://en.wikipedia.org/wiki/IATA_airport_code）。Cloudflare cf-ray 直接用 IATA 码；表内收录 Cloudflare 常见 Anycast 节点 + 主要枢纽机场。未知码返回空串。 */
public final class ColoNames {
    private static final Map<String, String> NAMES = new HashMap<>();

    static {
        String[][] data = {
            {"HKG", "香港"}, {"NRT", "东京"}, {"KIX", "大阪"}, {"ICN", "首尔"},
            {"SIN", "新加坡"}, {"TPE", "台北"}, {"KHH", "高雄"}, {"BKK", "曼谷"},
            {"KUL", "吉隆坡"}, {"MNL", "马尼拉"}, {"SGN", "胡志明市"}, {"HAN", "河内"},
            {"DPS", "巴厘岛"}, {"CGK", "雅加达"}, {"DEL", "德里"}, {"BOM", "孟买"},
            {"MAA", "金奈"}, {"BLR", "班加罗尔"}, {"HYD", "海得拉巴"}, {"CCU", "加尔各答"},
            {"CMB", "科伦坡"}, {"KHI", "卡拉奇"}, {"DXB", "迪拜"}, {"DOH", "多哈"},
            {"BAH", "巴林"}, {"KWI", "科威特"}, {"RUH", "利雅得"}, {"JED", "吉达"},
            {"TLV", "特拉维夫"}, {"IST", "伊斯坦布尔"},
            {"PEK", "北京"}, {"PKX", "北京"}, {"PVG", "上海"}, {"SHA", "上海"},
            {"CAN", "广州"}, {"SZX", "深圳"}, {"CTU", "成都"}, {"TFU", "成都"},
            {"CKG", "重庆"}, {"XIY", "西安"}, {"HGH", "杭州"}, {"NKG", "南京"},
            {"WUH", "武汉"}, {"CSX", "长沙"}, {"XMN", "厦门"}, {"TAO", "青岛"},
            {"SJW", "石家庄"}, {"FOC", "福州"}, {"KMG", "昆明"}, {"HRB", "哈尔滨"},
            {"SYX", "三亚"}, {"TNA", "济南"}, {"ZZV", "郑州"},
            {"SJC", "圣何塞"}, {"LAX", "洛杉矶"}, {"SEA", "西雅图"}, {"SFO", "旧金山"},
            {"ORD", "芝加哥"}, {"DFW", "达拉斯"}, {"IAH", "休斯敦"}, {"DEN", "丹佛"},
            {"ATL", "亚特兰大"}, {"MIA", "迈阿密"}, {"IAD", "华盛顿"}, {"EWR", "纽瓦克"},
            {"JFK", "纽约"}, {"BOS", "波士顿"}, {"PHL", "费城"}, {"MSP", "明尼阿波利斯"},
            {"PHX", "菲尼克斯"}, {"SLC", "盐湖城"}, {"PDX", "波特兰"}, {"SAN", "圣迭戈"},
            {"AUS", "奥斯汀"}, {"MCI", "堪萨斯城"}, {"STL", "圣路易斯"}, {"CLT", "夏洛特"},
            {"BUF", "布法罗"}, {"PIT", "匹兹堡"}, {"OMA", "奥马哈"}, {"SMF", "萨克拉门托"},
            {"YYZ", "多伦多"}, {"YVR", "温哥华"}, {"YYZ", "多伦多"}, {"YOW", "渥太华"},
            {"YUL", "蒙特利尔"}, {"YYC", "卡尔加里"},
            {"LHR", "伦敦"}, {"LGW", "伦敦"}, {"MAN", "曼彻斯特"}, {"CDG", "巴黎"},
            {"ORY", "巴黎"}, {"MRS", "马赛"}, {"FRA", "法兰克福"}, {"MUC", "慕尼黑"},
            {"HAM", "汉堡"}, {"BER", "柏林"}, {"DUS", "杜塞尔多夫"}, {"AMS", "阿姆斯特丹"},
            {"BRU", "布鲁塞尔"}, {"MAD", "马德里"}, {"BCN", "巴塞罗那"}, {"MXP", "米兰"},
            {"FCO", "罗马"}, {"MXP2", "米兰"}, {"ZRH", "苏黎世"}, {"GVA", "日内瓦"},
            {"VIE", "维也纳"}, {"CPH", "哥本哈根"}, {"ARN", "斯德哥尔摩"}, {"OSL", "奥斯陆"},
            {"HEL", "赫尔辛基"}, {"WAW", "华沙"}, {"PRG", "布拉格"}, {"BUD", "布达佩斯"},
            {"OTP", "布加勒斯特"}, {"SOF", "索非亚"}, {"ATH", "雅典"}, {"DUB", "都柏林"},
            {"LIS", "里斯本"}, {"KEF", "雷克雅未克"},
            {"GRU", "圣保罗"}, {"GIG", "里约热内卢"}, {"EZE", "布宜诺斯艾利斯"},
            {"SCL", "圣地亚哥"}, {"BOG", "波哥大"}, {"LIM", "利马"}, {"PTY", "巴拿马城"},
            {"MEX", "墨西哥城"}, {"QRO", "克雷塔罗"}, {"TIJ", "蒂华纳"},
            {"JNB", "约翰内斯堡"}, {"CPT", "开普敦"}, {"LOS", "拉各斯"}, {"NBO", "内罗毕"},
            {"ACC", "阿克拉"}, {"CMN", "卡萨布兰卡"}, {"CAI", "开罗"}, {"MRU", "毛里求斯"},
            {"SYD", "悉尼"}, {"MEL", "墨尔本"}, {"BNE", "布里斯班"}, {"PER", "珀斯"},
            {"AKL", "奥克兰"}, {"WLG", "惠灵顿"}, {"NOU", "努美阿"}, {"PPT", "帕皮提"},
        };
        for (String[] p : data) NAMES.put(p[0], p[1]);
    }

    /** 未知 colo 返回空串。 */
    public static String nameOf(String colo) {
        if (colo == null || colo.isEmpty()) return "";
        return NAMES.getOrDefault(colo.toUpperCase(), "");
    }
}
