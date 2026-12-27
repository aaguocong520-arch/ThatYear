//! 红色记忆 · 纪念日内核（Rust）
//!
//! 职责：
//!  1. 保存建国以来重大事件的原始数据（日期、标题、简介、详情）
//!  2. 计算距离下一次纪念日还有几天、已经过去多少周年
//!  3. 提供排序用的比较依据
//!
//! 不依赖任何第三方 crate，JNI 通过手写函数表索引与 Android 交互。

use std::ffi::{c_char, c_void, CStr, CString};

// ---------------------------------------------------------------- 事件数据

/// 一条纪念日记录
struct Event {
    id: &'static str,
    /// 公历日期 (年, 月, 日)
    date: (i32, u32, u32),
    title: &'static str,
    /// 一句话简介
    summary: &'static str,
    /// 详细说明
    detail: &'static str,
    /// 分类：建党 / 建军 / 抗战 / 建国 / 建设 / 改革 / 回归 / 科技 / 复兴
    category: &'static str,
}

/// 事件表：按时间先后排列
const EVENTS: &[Event] = &[
    Event {
        id: "cpc_founding",
        date: (1921, 7, 23),
        title: "中国共产党第一次全国代表大会召开",
        summary: "中国共产党宣告成立",
        detail: "1921 年 7 月 23 日，中国共产党第一次全国代表大会在上海开幕，后转移至浙江嘉兴南湖续会。大会通过党的第一个纲领，选举产生中央局，宣告中国共产党正式成立。7 月 1 日后来被确定为党的诞生纪念日。",
        category: "建党",
    },
    Event {
        id: "nanchang_uprising",
        date: (1927, 8, 1),
        title: "南昌起义",
        summary: "人民军队诞生，八一建军节由此而来",
        detail: "1927 年 8 月 1 日，中国共产党在江西南昌领导武装起义，打响了武装反抗国民党反动派的第一枪，标志着中国共产党独立领导武装斗争、创建人民军队的开始。8 月 1 日被定为中国人民解放军建军节。",
        category: "建军",
    },
    Event {
        id: "long_march_start",
        date: (1934, 10, 10),
        title: "中央红军开始长征",
        summary: "二万五千里长征启程",
        detail: "1934 年 10 月，中央红军主力从江西瑞金等地出发，开始战略转移。历时两年、纵横十余省、行程约二万五千里，1936 年 10 月红军三大主力在甘肃会宁、静宁将台堡会师，长征胜利结束。",
        category: "建军",
    },
    Event {
        id: "zunyi_meeting",
        date: (1935, 1, 15),
        title: "遵义会议",
        summary: "确立毛泽东在党中央和红军中的领导地位",
        detail: "1935 年 1 月 15 日至 17 日，中共中央政治局在贵州遵义召开扩大会议，纠正了“左”倾教条主义的军事路线，确立了以毛泽东为代表的正确领导，是党和红军历史上一个生死攸关的转折点。",
        category: "建党",
    },
    Event {
        id: "lugouqiao",
        date: (1937, 7, 7),
        title: "七七事变（卢沟桥事变）",
        summary: "全民族抗战爆发",
        detail: "1937 年 7 月 7 日夜，日军在北平西南卢沟桥附近挑起事端，中国守军奋起抵抗，标志着中国全民族抗战的开始。",
        category: "抗战",
    },
    Event {
        id: "victory_day",
        date: (1945, 9, 3),
        title: "中国人民抗日战争胜利纪念日",
        summary: "十四年抗战取得伟大胜利",
        detail: "1945 年 8 月 15 日日本宣布无条件投降，9 月 2 日正式签署投降书。1945 年 9 月 3 日被确定为中国人民抗日战争胜利纪念日，也是世界反法西斯战争胜利纪念日。",
        category: "抗战",
    },
    Event {
        id: "taiwan_recovery",
        date: (1945, 10, 25),
        title: "台湾光复",
        summary: "被日本侵占五十年的台湾重归中国",
        detail: "1945 年 10 月 25 日，中国政府在台北接受日本投降，宣告台湾及澎湖列岛重归中国版图，台湾光复。",
        category: "抗战",
    },
    Event {
        id: "cpc_1949",
        date: (1949, 9, 21),
        title: "中国人民政治协商会议第一届全体会议",
        summary: "通过《共同纲领》，决定建立新中国",
        detail: "1949 年 9 月 21 日至 30 日，中国人民政治协商会议第一届全体会议在北平召开，通过《中国人民政治协商会议共同纲领》，决定国名、国旗、国歌、首都和纪年，选举中央人民政府委员会。",
        category: "建国",
    },
    Event {
        id: "founding_ceremony",
        date: (1949, 10, 1),
        title: "中华人民共和国成立（开国大典）",
        summary: "中国人民从此站起来了",
        detail: "1949 年 10 月 1 日下午 3 时，开国大典在北京天安门广场举行，毛泽东主席宣告中华人民共和国中央人民政府成立，亲手升起第一面五星红旗。10 月 1 日为中华人民共和国国庆日。",
        category: "建国",
    },
    Event {
        id: "first_constitution",
        date: (1954, 9, 15),
        title: "第一届全国人民代表大会召开",
        summary: "通过新中国第一部宪法",
        detail: "1954 年 9 月 15 日，第一届全国人民代表大会第一次会议在北京开幕，通过《中华人民共和国宪法》，这是新中国第一部社会主义类型的宪法，确定了人民代表大会制度。",
        category: "建国",
    },
    Event {
        id: "un_seat",
        date: (1971, 10, 25),
        title: "恢复中华人民共和国在联合国的合法席位",
        summary: "第 2758 号决议通过",
        detail: "1971 年 10 月 25 日，联合国大会通过第 2758 号决议，恢复中华人民共和国在联合国的一切合法权利，并立即把台湾当局的代表从联合国及其一切所属机构中驱逐出去。",
        category: "复兴",
    },
    Event {
        id: "reform_opening",
        date: (1978, 12, 18),
        title: "十一届三中全会召开",
        summary: "改革开放的起点",
        detail: "1978 年 12 月 18 日至 22 日，中国共产党第十一届中央委员会第三次全体会议在北京召开，作出把党和国家工作重心转移到经济建设上来、实行改革开放的历史性决策。",
        category: "改革",
    },
    Event {
        id: "hongkong_return",
        date: (1997, 7, 1),
        title: "香港回归祖国",
        summary: "“一国两制”成功实践",
        detail: "1997 年 7 月 1 日零时，中国政府对香港恢复行使主权，中华人民共和国香港特别行政区成立，英国对香港长达 150 多年的殖民统治宣告结束。",
        category: "回归",
    },
    Event {
        id: "macau_return",
        date: (1999, 12, 20),
        title: "澳门回归祖国",
        summary: "中国对澳门恢复行使主权",
        detail: "1999 年 12 月 20 日零时，中国政府对澳门恢复行使主权，中华人民共和国澳门特别行政区成立，葡萄牙在澳门四百多年的统治结束。",
        category: "回归",
    },
    Event {
        id: "wto",
        date: (2001, 12, 11),
        title: "中国正式加入世界贸易组织",
        summary: "深度融入全球经济",
        detail: "2001 年 12 月 11 日，中国正式成为世界贸易组织成员，标志着中国对外开放进入新阶段，此后中国成为世界第一大贸易国。",
        category: "改革",
    },
    Event {
        id: "beijing_olympics",
        date: (2008, 8, 8),
        title: "北京奥运会开幕",
        summary: "实现百年奥运梦想",
        detail: "2008 年 8 月 8 日，第 29 届夏季奥林匹克运动会在北京开幕，中国首次举办夏季奥运会，并以 51 枚金牌位居金牌榜首位。2022 年北京又举办冬奥会，成为世界首个“双奥之城”。",
        category: "复兴",
    },
    Event {
        id: "poverty_relief",
        date: (2021, 2, 25),
        title: "脱贫攻坚战取得全面胜利",
        summary: "近一亿农村贫困人口全部脱贫",
        detail: "2021 年 2 月 25 日，全国脱贫攻坚总结表彰大会宣布，中国现行标准下 9899 万农村贫困人口全部脱贫，832 个贫困县全部摘帽，12.8 万个贫困村全部出列，历史性地解决了绝对贫困问题。",
        category: "复兴",
    },
    Event {
        id: "cpc_centennial",
        date: (2021, 7, 1),
        title: "中国共产党成立一百周年",
        summary: "百年华诞，全面建成小康社会",
        detail: "2021 年 7 月 1 日，庆祝中国共产党成立 100 周年大会在北京天安门广场举行，宣告中国全面建成小康社会、历史性地解决了绝对贫困问题。",
        category: "建党",
    },

    Event {
        id: "nine_eighteen",
        date: (1931, 9, 18),
        title: "九一八事变",
        summary: "中国人民抗日战争的起点",
        detail: "1931 年 9 月 18 日，日本关东军炸毁沈阳柳条湖附近铁路，反诬中国军队所为，随即进攻沈阳，中国人民抗日战争由此开始。",
        category: "抗战",
    },
    Event {
        id: "long_march_victory",
        date: (1936, 10, 22),
        title: "红军长征胜利结束",
        summary: "三大主力会宁会师",
        detail: "1936 年 10 月，红一、红二、红四方面军在甘肃会宁、静宁将台堡会师，历时两年的长征胜利结束，行程约二万五千里。",
        category: "建军",
    },
    Event {
        id: "hundred_regiments",
        date: (1940, 8, 20),
        title: "百团大战",
        summary: "敌后战场规模最大的进攻战役",
        detail: "1940 年 8 月至 1941 年 1 月，八路军在华北发动百团大战，参战兵力达 105 个团，是抗战中八路军主动出击规模最大的一次战役。",
        category: "抗战",
    },
    Event {
        id: "nanjing_liberation",
        date: (1949, 4, 23),
        title: "南京解放",
        summary: "渡江战役胜利，国民党统治覆灭",
        detail: "1949 年 4 月 23 日，人民解放军占领南京，宣告国民党二十二年统治的覆灭。渡江战役自 4 月 20 日夜发起，历时 42 天。",
        category: "建国",
    },
    Event {
        id: "mao_passing",
        date: (1976, 9, 9),
        title: "教员逝世纪念日",
        summary: "缅怀伟人，继承遗志",
        detail: "1976 年 9 月 9 日零时十分，毛泽东在北京逝世，享年 83 岁。他领导中国人民改变了国家和民族的命运，其思想与精神影响深远。",
        category: "人物",
    },
    Event {
        id: "truth_criterion",
        date: (1978, 5, 11),
        title: "《实践是检验真理的唯一标准》发表",
        summary: "思想解放的先声",
        detail: "1978 年 5 月 11 日，《光明日报》以特约评论员名义发表《实践是检验真理的唯一标准》，引发全国性的真理标准问题大讨论，为改革开放作了思想准备。",
        category: "改革",
    },
    Event {
        id: "first_olympic_gold",
        date: (1984, 7, 29),
        title: "中国实现奥运金牌零的突破",
        summary: "许海峰射落首金",
        detail: "1984 年 7 月 29 日，许海峰在洛杉矶奥运会男子手枪慢射比赛中夺冠，为中国赢得第一枚奥运金牌。",
        category: "复兴",
    },
    Event {
        id: "asian_games_1990",
        date: (1990, 9, 22),
        title: "北京亚运会开幕",
        summary: "中国首次承办综合性国际运动会",
        detail: "1990 年 9 月 22 日，第 11 届亚洲运动会在北京开幕，这是中国第一次承办综合性国际体育大赛。",
        category: "复兴",
    },
    Event {
        id: "expo_2010",
        date: (2010, 5, 1),
        title: "上海世博会开幕",
        summary: "首次在发展中国家举办的综合类世博会",
        detail: "2010 年 5 月 1 日，中国 2010 年上海世界博览会开幕，为期 184 天，是首次在发展中国家举办的注册类世界博览会。",
        category: "复兴",
    },
    Event {
        id: "liaoning_carrier",
        date: (2012, 9, 25),
        title: "辽宁舰交付海军",
        summary: "中国第一艘航空母舰入列",
        detail: "2012 年 9 月 25 日，中国第一艘航空母舰辽宁舰正式交付海军，中国海军进入航母时代。",
        category: "复兴",
    },
    Event {
        id: "beijing_winter_olympics",
        date: (2022, 2, 4),
        title: "北京冬奥会开幕",
        summary: "北京成为世界首个“双奥之城”",
        detail: "2022 年 2 月 4 日，第 24 届冬季奥林匹克运动会在北京开幕，北京成为世界上首个既举办过夏奥会又举办过冬奥会的城市。",
        category: "复兴",
    },
    Event {
        id: "zhou_passing",
        date: (1976, 1, 8),
        title: "周恩来逝世纪念日",
        summary: "人民的好总理",
        detail: "1976 年 1 月 8 日，周恩来在北京逝世，享年 78 岁。他担任共和国总理 26 年，鞠躬尽瘁、死而后已。",
        category: "人物",
    },
    Event {
        id: "zhu_passing",
        date: (1976, 7, 6),
        title: "朱德逝世纪念日",
        summary: "红军之父、人民军队主要缔造者之一",
        detail: "1976 年 7 月 6 日，朱德在北京逝世，享年 90 岁。他是中国人民解放军主要缔造者之一，被誉为“红军之父”。",
        category: "人物",
    },
    Event {
        id: "deng_passing",
        date: (1997, 2, 19),
        title: "邓小平逝世纪念日",
        summary: "改革开放的总设计师",
        detail: "1997 年 2 月 19 日，邓小平在北京逝世，享年 93 岁。他是中国社会主义改革开放和现代化建设的总设计师。",
        category: "人物",
    },
    Event {
        id: "jinggangshan",
        date: (1927, 10, 1),
        title: "井冈山革命根据地创建",
        summary: "农村包围城市道路的开端",
        detail: "1927 年 10 月，毛泽东率领秋收起义部队到达井冈山，创建了中国第一个农村革命根据地，开辟了农村包围城市、武装夺取政权的道路。",
        category: "建军",
    },
    Event {
        id: "gutian",
        date: (1929, 12, 28),
        title: "古田会议",
        summary: "思想建党、政治建军原则的确立",
        detail: "1929 年 12 月 28 日至 29 日，红四军第九次党代会在福建上杭古田召开，确立了思想建党、政治建军的原则。",
        category: "建党",
    },
    Event {
        id: "one_two_nine",
        date: (1935, 12, 9),
        title: "一二·九运动",
        summary: "抗日救亡运动的高潮",
        detail: "1935 年 12 月 9 日，北平学生举行抗日救国示威游行，反对华北自治，掀起全国抗日救亡运动的新高潮。",
        category: "抗战",
    },
    Event {
        id: "xian_incident",
        date: (1936, 12, 12),
        title: "西安事变",
        summary: "抗日民族统一战线初步形成",
        detail: "1936 年 12 月 12 日，张学良、杨虎城发动西安事变。经中共斡旋，事变和平解决，促成第二次国共合作、抗日民族统一战线初步形成。",
        category: "抗战",
    },
    Event {
        id: "cpc_7th",
        date: (1945, 4, 23),
        title: "中国共产党第七次全国代表大会",
        summary: "确立毛泽东思想为党的指导思想",
        detail: "1945 年 4 月 23 日至 6 月 11 日，中共七大在延安召开，确立毛泽东思想为全党的指导思想，为抗战胜利和新民主主义革命胜利奠定基础。",
        category: "建党",
    },
    Event {
        id: "liaoshen",
        date: (1948, 9, 12),
        title: "辽沈战役",
        summary: "解放战争三大战役首战",
        detail: "1948 年 9 月 12 日至 11 月 2 日，东北野战军发起辽沈战役，历时 52 天，解放东北全境。",
        category: "建国",
    },
    Event {
        id: "huaihai",
        date: (1948, 11, 6),
        title: "淮海战役",
        summary: "人民群众用小推车推出来的胜利",
        detail: "1948 年 11 月 6 日至 1949 年 1 月 10 日，华东、中原野战军发起淮海战役，共歼敌 55 万余人，陈毅说这是人民群众用小车推出来的胜利。",
        category: "建国",
    },
    Event {
        id: "pingjin",
        date: (1948, 11, 29),
        title: "平津战役",
        summary: "北平和平解放",
        detail: "1948 年 11 月 29 日至 1949 年 1 月 31 日，东北、华北野战军发起平津战役，北平和平解放。",
        category: "建国",
    },
    Event {
        id: "second_plenum",
        date: (1949, 3, 5),
        title: "七届二中全会",
        summary: "提出“两个务必”",
        detail: "1949 年 3 月 5 日至 13 日，中共七届二中全会在河北西柏坡召开，提出党的工作重心由乡村转移到城市，告诫全党做到“两个务必”。",
        category: "建国",
    },
    Event {
        id: "land_reform_law",
        date: (1950, 6, 30),
        title: "《中华人民共和国土地改革法》公布",
        summary: "彻底废除封建土地制度",
        detail: "1950 年 6 月 30 日，《中华人民共和国土地改革法》公布施行，到 1952 年底，除部分少数民族地区外，全国土地改革基本完成。",
        category: "建国",
    },
    Event {
        id: "bandung",
        date: (1955, 4, 18),
        title: "万隆会议",
        summary: "和平共处五项原则走向世界",
        detail: "1955 年 4 月 18 日至 24 日，亚非会议在印度尼西亚万隆举行，周恩来率中国代表团出席，提出“求同存异”方针。",
        category: "复兴",
    },
    Event {
        id: "learn_from_leifeng",
        date: (1963, 3, 5),
        title: "学雷锋纪念日",
        summary: "为人民服务的精神丰碑",
        detail: "1963 年 3 月 5 日，毛泽东“向雷锋同志学习”的题词发表，此后 3 月 5 日成为学雷锋纪念日。",
        category: "人物",
    },
    Event {
        id: "nixon_visit",
        date: (1972, 2, 21),
        title: "尼克松访华",
        summary: "《上海公报》发表，中美关系破冰",
        detail: "1972 年 2 月 21 日至 28 日，美国总统尼克松访华，中美双方在上海发表《联合公报》，标志两国关系开始走向正常化。",
        category: "复兴",
    },
    Event {
        id: "china_us_ties",
        date: (1979, 1, 1),
        title: "中美正式建交",
        summary: "两国关系实现正常化",
        detail: "1979 年 1 月 1 日，中美两国正式建立外交关系。",
        category: "复兴",
    },
    Event {
        id: "southern_tour",
        date: (1992, 1, 18),
        title: "邓小平南方谈话",
        summary: "改革开放再出发",
        detail: "1992 年 1 月 18 日至 2 月 21 日，邓小平视察武昌、深圳、珠海、上海等地并发表重要谈话，强调发展才是硬道理，推动改革开放进入新阶段。",
        category: "改革",
    },
    Event {
        id: "olympic_bid",
        date: (2001, 7, 13),
        title: "北京申奥成功",
        summary: "举国欢腾的一夜",
        detail: "2001 年 7 月 13 日，国际奥委会在莫斯科宣布北京获得 2008 年第 29 届夏季奥运会主办权。",
        category: "复兴",
    },
    Event {
        id: "cpc_18th",
        date: (2012, 11, 8),
        title: "中国共产党第十八次全国代表大会",
        summary: "中国特色社会主义进入新时代",
        detail: "2012 年 11 月 8 日至 14 日，中共十八大在北京召开，提出全面建成小康社会的目标。",
        category: "建党",
    },
    Event {
        id: "wuzhen",
        date: (1935, 10, 19),
        title: "中央红军到达陕北吴起镇",
        summary: "长征落脚点，中国革命大本营奠基",
        detail: "1935 年 10 月 19 日，中央红军到达陕北吴起镇，胜利完成长征，为党中央把中国革命大本营放在西北奠定基础。",
        category: "建军",
    },
    Event {
        id: "sun_yatsen_birth",
        date: (1866, 11, 12),
        title: "孙中山诞辰",
        summary: "伟大的民族英雄、中国民主革命的伟大先驱",
        detail: "1866 年 11 月 12 日，孙中山生于广东香山（今中山）。他领导辛亥革命推翻清朝统治，结束两千多年君主专制制度，提出三民主义，被尊称为中国民主革命的伟大先驱。",
        category: "人物",
    },
    Event {
        id: "mao_birth",
        date: (1893, 12, 26),
        title: "教员诞辰",
        summary: "中国人民的伟大领袖",
        detail: "1893 年 12 月 26 日，毛泽东生于湖南湘潭韶山冲。他领导中国人民取得新民主主义革命胜利、建立中华人民共和国，是中国共产党、中国人民解放军和中华人民共和国的主要缔造者。",
        category: "人物",
    },
    Event {
        id: "zhou_birth",
        date: (1898, 3, 5),
        title: "周恩来诞辰",
        summary: "人民的好总理",
        detail: "1898 年 3 月 5 日，周恩来生于江苏淮安。他长期担任党和国家主要领导人，任共和国总理 26 年，鞠躬尽瘁、死而后已。",
        category: "人物",
    },
    Event {
        id: "zhu_birth",
        date: (1886, 12, 1),
        title: "朱德诞辰",
        summary: "红军之父、人民军队主要缔造者之一",
        detail: "1886 年 12 月 1 日，朱德生于四川仪陇。他是中国人民解放军主要缔造者之一，被誉为“红军之父”，长期担任人民军队总司令。",
        category: "人物",
    },
    Event {
        id: "deng_birth",
        date: (1904, 8, 22),
        title: "邓小平诞辰",
        summary: "改革开放的总设计师",
        detail: "1904 年 8 月 22 日，邓小平生于四川广安。他是中国社会主义改革开放和现代化建设的总设计师，开创了中国特色社会主义道路。",
        category: "人物",
    },
    Event {
        id: "liu_birth",
        date: (1898, 11, 24),
        title: "刘少奇诞辰",
        summary: "党和国家的卓越领导人",
        detail: "1898 年 11 月 24 日，刘少奇生于湖南宁乡。他是党和国家卓越的领导人，在党的建设、国家政权建设等方面有重要贡献。",
        category: "人物",
    },
    Event {
        id: "yang_kaihui",
        date: (1930, 11, 14),
        title: "杨开慧就义",
        summary: "毛泽东的夫人、中国共产党早期党员、革命烈士",
        detail: "杨开慧（1901—1930），湖南长沙人，毛泽东的夫人。1921 年加入中国共产党，长期在长沙、上海、广州等地从事党的地下工作。1930 年 10 月被捕，11 月 14 日在长沙浏阳门外识字岭就义，年仅 29 岁。",
        category: "人物",
    },
    Event {
        id: "li_dazhao",
        date: (1927, 4, 28),
        title: "李大钊就义",
        summary: "中国共产主义运动的先驱、中国共产党主要创始人之一",
        detail: "李大钊（1889—1927），河北乐亭人。1927 年 4 月 6 日在北京被捕，4 月 28 日在北京英勇就义，年仅 38 岁。",
        category: "烈士",
    },
    Event {
        id: "chen_yannian",
        date: (1927, 7, 4),
        title: "陈延年就义",
        summary: "陈独秀长子、中共早期领导人",
        detail: "陈延年（1898—1927），安徽怀宁人。1927 年 7 月 4 日在上海龙华就义，年仅 29 岁。",
        category: "烈士",
    },
    Event {
        id: "lu_deming",
        date: (1927, 9, 25),
        title: "卢德铭牺牲",
        summary: "秋收起义总指挥",
        detail: "卢德铭（1905—1927），四川自贡人。1927 年 9 月 25 日在江西萍乡芦溪牺牲，年仅 22 岁。",
        category: "烈士",
    },
    Event {
        id: "zhang_tailei",
        date: (1927, 12, 12),
        title: "张太雷牺牲",
        summary: "广州起义领导人、中共早期领导人",
        detail: "张太雷（1898—1927），江苏常州人。1927 年 12 月 12 日在广州起义中牺牲，年仅 29 岁。",
        category: "烈士",
    },
    Event {
        id: "xia_minghan",
        date: (1928, 3, 20),
        title: "夏明翰就义",
        summary: "《就义诗》作者",
        detail: "夏明翰（1900—1928），湖南衡阳人。1928 年 3 月 20 日在汉口就义，年仅 28 岁。临刑前写下「砍头不要紧，只要主义真」。",
        category: "烈士",
    },
    Event {
        id: "luo_yinong",
        date: (1928, 4, 21),
        title: "罗亦农就义",
        summary: "中共早期领导人",
        detail: "罗亦农（1902—1928），湖南湘潭人。1928 年 4 月 21 日在上海龙华就义，年仅 26 岁。",
        category: "烈士",
    },
    Event {
        id: "xiang_jingyu",
        date: (1928, 5, 1),
        title: "向警予就义",
        summary: "中国共产党唯一女创始人、妇女运动先驱",
        detail: "向警予（1895—1928），湖南溆浦人。1928 年 5 月 1 日在武汉就义，年仅 33 岁。",
        category: "烈士",
    },
    Event {
        id: "chen_qiaonian",
        date: (1928, 6, 6),
        title: "陈乔年就义",
        summary: "陈独秀次子、中共早期领导人",
        detail: "陈乔年（1902—1928），安徽怀宁人。1928 年 6 月 6 日在上海龙华就义，年仅 26 岁。",
        category: "烈士",
    },
    Event {
        id: "mao_zejian2",
        date: (1929, 8, 20),
        title: "毛泽建就义",
        summary: "毛泽东堂妹、女游击队长",
        detail: "毛泽建（1905—1929），湖南湘潭人。1929 年 8 月 20 日在衡山就义，年仅 24 岁。",
        category: "烈士",
    },
    Event {
        id: "peng_pai",
        date: (1929, 8, 30),
        title: "彭湃就义",
        summary: "农民运动领袖",
        detail: "彭湃（1896—1929），广东海丰人。1929 年 8 月 30 日在上海龙华就义，年仅 33 岁。",
        category: "烈士",
    },
    Event {
        id: "deng_enming",
        date: (1931, 4, 5),
        title: "邓恩铭就义",
        summary: "中共一大代表",
        detail: "邓恩铭（1901—1931），贵州荔波人。1931 年 4 月 5 日在济南就义，年仅 30 岁。",
        category: "烈士",
    },
    Event {
        id: "yun_daiying",
        date: (1931, 4, 29),
        title: "恽代英就义",
        summary: "中共早期青年运动领导人",
        detail: "恽代英（1895—1931），江苏武进人。1931 年 4 月 29 日在南京就义，年仅 36 岁。",
        category: "烈士",
    },
    Event {
        id: "cai_hesen",
        date: (1931, 8, 4),
        title: "蔡和森牺牲",
        summary: "中共早期领导人、理论家",
        detail: "蔡和森（1895—1931），湖南双峰人。1931 年 8 月 4 日在广州牺牲，年仅 36 岁。",
        category: "烈士",
    },
    Event {
        id: "huang_gonglue",
        date: (1931, 9, 15),
        title: "黄公略牺牲",
        summary: "红军将领",
        detail: "黄公略（1898—1931），湖南湘乡人。1931 年 9 月 15 日在江西吉安牺牲，年仅 33 岁。",
        category: "烈士",
    },
    Event {
        id: "wei_baqun",
        date: (1932, 10, 19),
        title: "韦拔群牺牲",
        summary: "百色起义领导人之一",
        detail: "韦拔群（1894—1932），广西东兰人。1932 年 10 月 19 日在东兰牺牲，年仅 38 岁。",
        category: "烈士",
    },
    Event {
        id: "zhao_bosheng",
        date: (1933, 1, 8),
        title: "赵博生牺牲",
        summary: "宁都起义领导人",
        detail: "赵博生（1897—1933），河北黄骅人。1933 年 1 月 8 日在江西南城牺牲，年仅 36 岁。",
        category: "烈士",
    },
    Event {
        id: "deng_zhongxia",
        date: (1933, 9, 21),
        title: "邓中夏就义",
        summary: "工人运动领袖",
        detail: "邓中夏（1894—1933），湖南宜章人。1933 年 9 月 21 日在南京雨花台就义，年仅 39 岁。",
        category: "烈士",
    },
    Event {
        id: "ji_hongchang",
        date: (1934, 11, 24),
        title: "吉鸿昌就义",
        summary: "抗日名将",
        detail: "吉鸿昌（1895—1934），河南扶沟人。1934 年 11 月 24 日在北平就义，年仅 39 岁。",
        category: "烈士",
    },
    Event {
        id: "xun_huaizhou",
        date: (1934, 12, 16),
        title: "寻淮洲牺牲",
        summary: "红军最年轻的军团长",
        detail: "寻淮洲（1912—1934），湖南浏阳人。1934 年 12 月 16 日在安徽太平（今黄山）牺牲，年仅 22 岁。",
        category: "烈士",
    },
    Event {
        id: "chen_shuxiang",
        date: (1934, 12, 18),
        title: "陈树湘牺牲",
        summary: "断肠明志的红三十四师师长",
        detail: "陈树湘（1905—1934），湖南长沙人。1934 年 12 月 18 日在湘江战役突围中伤重被俘，断肠明志，年仅 29 岁。",
        category: "烈士",
    },
    Event {
        id: "he_shuheng",
        date: (1935, 2, 24),
        title: "何叔衡牺牲",
        summary: "中共一大代表",
        detail: "何叔衡（1876—1935），湖南宁乡人。1935 年 2 月 24 日在福建长汀突围中牺牲，时年 59 岁。",
        category: "烈士",
    },
    Event {
        id: "mao_zetian",
        date: (1935, 4, 26),
        title: "毛泽覃牺牲",
        summary: "毛泽东三弟、红军独立师师长",
        detail: "毛泽覃（1905—1935），湖南湘潭人。1935 年 4 月 26 日在江西瑞金牺牲，年仅 30 岁。",
        category: "烈士",
    },
    Event {
        id: "qu_qiubai",
        date: (1935, 6, 18),
        title: "瞿秋白就义",
        summary: "中共早期领导人、文学家",
        detail: "瞿秋白（1899—1935），江苏常州人。1935 年 6 月 18 日在福建长汀就义，年仅 36 岁。盘坐草地，从容饮弹。",
        category: "烈士",
    },
    Event {
        id: "fang_zhimin",
        date: (1935, 8, 6),
        title: "方志敏就义",
        summary: "《可爱的中国》作者",
        detail: "方志敏（1899—1935），江西弋阳人。1935 年 8 月 6 日在南昌就义，年仅 36 岁。狱中写下《可爱的中国》《清贫》。",
        category: "烈士",
    },
    Event {
        id: "liu_zhidan",
        date: (1936, 4, 14),
        title: "刘志丹牺牲",
        summary: "陕北革命根据地创建人",
        detail: "刘志丹（1903—1936），陕西保安（今志丹）人。1936 年 4 月 14 日在山西中阳三交镇牺牲，年仅 33 岁。",
        category: "烈士",
    },
    Event {
        id: "zhao_yiman",
        date: (1936, 8, 2),
        title: "赵一曼就义",
        summary: "东北抗日女英雄",
        detail: "赵一曼（1905—1936），四川宜宾人。1936 年 8 月 2 日在珠河（今尚志）就义，年仅 31 岁。",
        category: "烈士",
    },
    Event {
        id: "dong_zhentang",
        date: (1937, 1, 20),
        title: "董振堂牺牲",
        summary: "宁都起义领导人、红五军团长",
        detail: "董振堂（1895—1937），河北新河人。1937 年 1 月 20 日在甘肃高台牺牲，时年 42 岁。",
        category: "烈士",
    },
    Event {
        id: "yang_jingyu",
        date: (1940, 2, 23),
        title: "杨靖宇牺牲",
        summary: "东北抗日联军主要创建人",
        detail: "杨靖宇（1905—1940），河南确山人。1940 年 2 月 23 日在吉林濛江（今靖宇）牺牲，时年 35 岁。胃中仅有枯草、树皮和棉絮。",
        category: "烈士",
    },
    Event {
        id: "zhao_shangzhi",
        date: (1942, 2, 12),
        title: "赵尚志牺牲",
        summary: "东北抗日联军创建人",
        detail: "赵尚志（1908—1942），辽宁朝阳人。1942 年 2 月 12 日在黑龙江鹤岗梧桐河牺牲，年仅 34 岁。",
        category: "烈士",
    },
    Event {
        id: "zuo_quan",
        date: (1942, 5, 25),
        title: "左权牺牲",
        summary: "八路军副参谋长",
        detail: "左权（1905—1942），湖南醴陵人。1942 年 5 月 25 日在山西辽县（今左权）十字岭牺牲，时年 37 岁。",
        category: "烈士",
    },
    Event {
        id: "mao_zemin",
        date: (1943, 9, 27),
        title: "毛泽民牺牲",
        summary: "毛泽东二弟、红色金融事业奠基人",
        detail: "毛泽民（1896—1943），湖南湘潭人。1943 年 9 月 27 日在新疆迪化（今乌鲁木齐）牺牲，时年 47 岁。",
        category: "烈士",
    },
    Event {
        id: "zhang_side",
        date: (1944, 9, 5),
        title: "张思德牺牲",
        summary: "《为人民服务》所纪念的战士",
        detail: "张思德（1915—1944），四川仪陇人。1944 年 9 月 5 日在陕北安塞烧炭时因炭窑崩塌牺牲，年仅 29 岁。",
        category: "烈士",
    },
    Event {
        id: "ye_ting",
        date: (1946, 4, 8),
        title: "叶挺遇难",
        summary: "新四军军长",
        detail: "叶挺（1896—1946），广东惠阳人。1946 年 4 月 8 日由重庆返延安途中，因飞机失事在山西兴县黑茶山遇难，时年 50 岁。",
        category: "烈士",
    },
    Event {
        id: "wang_ruofei",
        date: (1946, 4, 8),
        title: "王若飞遇难",
        summary: "中共谈判代表",
        detail: "王若飞（1896—1946），贵州安顺人。1946 年 4 月 8 日与叶挺等同机在黑茶山遇难，时年 50 岁。",
        category: "烈士",
    },
    Event {
        id: "liu_hulan",
        date: (1947, 1, 12),
        title: "刘胡兰就义",
        summary: "「生的伟大，死的光荣」",
        detail: "刘胡兰（1932—1947），山西文水人。1947 年 1 月 12 日在云周西村就义，年仅 15 岁。毛泽东为其题词「生的伟大，死的光荣」。",
        category: "烈士",
    },
    Event {
        id: "dong_cunrui",
        date: (1948, 5, 25),
        title: "董存瑞牺牲",
        summary: "舍身炸碉堡的战斗英雄",
        detail: "董存瑞（1929—1948），河北怀来人。1948 年 5 月 25 日在隆化战斗中舍身炸碉堡，年仅 19 岁。",
        category: "烈士",
    },
    Event {
        id: "jiang_zhujun",
        date: (1949, 11, 14),
        title: "江竹筠就义",
        summary: "《红岩》中江姐的原型",
        detail: "江竹筠（1920—1949），四川自贡人。1949 年 11 月 14 日在重庆渣滓洞就义，年仅 29 岁。",
        category: "烈士",
    },
    Event {
        id: "mao_anying",
        date: (1950, 11, 25),
        title: "毛岸英牺牲",
        summary: "毛泽东长子、志愿军战士",
        detail: "毛岸英（1922—1950），湖南长沙人。1950 年 11 月 25 日在朝鲜大榆洞遭美军轰炸牺牲，年仅 28 岁。",
        category: "烈士",
    },
    Event {
        id: "qiu_shaoyun",
        date: (1952, 10, 12),
        title: "邱少云牺牲",
        summary: "纪律重于生命的战斗英雄",
        detail: "邱少云（1926—1952），四川铜梁人。1952 年 10 月 12 日在朝鲜平康前线潜伏中被烈火烧身，为不暴露部队一动不动，壮烈牺牲，年仅 26 岁。",
        category: "烈士",
    },
    Event {
        id: "huang_jiguang",
        date: (1952, 10, 20),
        title: "黄继光牺牲",
        summary: "舍身堵枪眼的特级英雄",
        detail: "黄继光（1931—1952），四川中江人。1952 年 10 月 20 日在朝鲜上甘岭战役中用胸膛堵住敌人枪眼，年仅 21 岁。",
        category: "烈士",
    },
    Event {
        id: "lei_feng",
        date: (1962, 8, 15),
        title: "雷锋因公殉职",
        summary: "「把有限的生命投入到无限的为人民服务中去」",
        detail: "雷锋（1940—1962），湖南望城人。1962 年 8 月 15 日在辽宁抚顺因公殉职，年仅 22 岁。毛泽东题词「向雷锋同志学习」。",
        category: "烈士",
    },
];

/// 按日期升序排列的索引（纪念日列表按历史时间顺序展示）
fn sorted_indices() -> Vec<usize> {
    let mut idx: Vec<usize> = (0..EVENTS.len()).collect();
    idx.sort_by_key(|&i| (EVENTS[i].date.0, EVENTS[i].date.1, EVENTS[i].date.2));
    idx
}

pub fn event_count() -> i32 {
    EVENTS.len() as i32
}


// ---------------------------------------------------------------- 每日一句

/// 语录：正文 + 出处
struct Quote {
    text: &'static str,
    source: &'static str,
    kind: &'static str, // 诗词 / 选集 / 讲话
}

const QUOTES: &[Quote] = &[
    Quote { text: "俱往矣，数风流人物，还看今朝。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "红军不怕远征难，万水千山只等闲。", source: "《七律·长征》", kind: "诗词" },
    Quote { text: "雄关漫道真如铁，而今迈步从头越。", source: "《忆秦娥·娄山关》", kind: "诗词" },
    Quote { text: "不到长城非好汉，屈指行程二万。", source: "《清平乐·六盘山》", kind: "诗词" },
    Quote { text: "一年一度秋风劲，不似春光，胜似春光。", source: "《采桑子·重阳》", kind: "诗词" },
    Quote { text: "待到山花烂漫时，她在丛中笑。", source: "《卜算子·咏梅》", kind: "诗词" },
    Quote { text: "钟山风雨起苍黄，百万雄师过大江。", source: "《七律·人民解放军占领南京》", kind: "诗词" },
    Quote { text: "才饮长沙水，又食武昌鱼。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "我失骄杨君失柳，杨柳轻飏直上重霄九。", source: "《蝶恋花·答李淑一》", kind: "诗词" },
    Quote { text: "飒爽英姿五尺枪，曙光初照演兵场。", source: "《七绝·为女民兵题照》", kind: "诗词" },
    Quote { text: "多少事，从来急；天地转，光阴迫。一万年太久，只争朝夕。", source: "《满江红·和郭沫若同志》", kind: "诗词" },
    Quote { text: "横空出世，莽昆仑，阅尽人间春色。", source: "《念奴娇·昆仑》", kind: "诗词" },
    Quote { text: "万木霜天红烂漫，天兵怒气冲霄汉。", source: "《渔家傲·反第一次大“围剿”》", kind: "诗词" },
    Quote { text: "山，快马加鞭未下鞍。惊回首，离天三尺三。", source: "《十六字令三首》", kind: "诗词" },
    Quote { text: "赤橙黄绿青蓝紫，谁持彩练当空舞？", source: "《菩萨蛮·大柏地》", kind: "诗词" },
    Quote { text: "独立寒秋，湘江北去，橘子洲头。", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "问苍茫大地，谁主沉浮？", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "战地黄花分外香。", source: "《采桑子·重阳》", kind: "诗词" },
    Quote { text: "宜将剩勇追穷寇，不可沽名学霸王。", source: "《七律·人民解放军占领南京》", kind: "诗词" },
    Quote { text: "牢骚太盛防肠断，风物长宜放眼量。", source: "《七律·和柳亚子先生》", kind: "诗词" },
    Quote { text: "身无半亩，心忧天下；读破万卷，神交古人。", source: "早年读书批注", kind: "讲话" },
    Quote { text: "我们的同志在困难的时候，要看到成绩，要看到光明，要提高我们的勇气。", source: "《为人民服务》", kind: "选集" },
    Quote { text: "人总是要有点精神的。", source: "《为人民服务》讲话精神", kind: "讲话" },
    Quote { text: "下定决心，不怕牺牲，排除万难，去争取胜利。", source: "《愚公移山》", kind: "选集" },
    Quote { text: "一个人能力有大小，但只要有这点精神，就是一个高尚的人，一个纯粹的人，一个有道德的人，一个脱离了低级趣味的人，一个有益于人民的人。", source: "《纪念白求恩》", kind: "选集" },
    Quote { text: "星星之火，可以燎原。", source: "《星星之火，可以燎原》", kind: "选集" },
    Quote { text: "没有调查，就没有发言权。", source: "《反对本本主义》", kind: "选集" },
    Quote { text: "实事求是，有的放矢。", source: "《改造我们的学习》", kind: "选集" },
    Quote { text: "惩前毖后，治病救人。", source: "《整顿党的作风》", kind: "选集" },
    Quote { text: "我们都是来自五湖四海，为了一个共同的革命目标，走到一起来了。", source: "《为人民服务》", kind: "选集" },
    Quote { text: "军民团结如一人，试看天下谁能敌。", source: "《杂言诗·八连颂》", kind: "诗词" },
    Quote { text: "战略上藐视敌人，战术上重视敌人。", source: "关于战略战术的论述", kind: "讲话" },
    Quote { text: "一切反动派都是纸老虎。", source: "1946 年与美国记者斯特朗的谈话", kind: "讲话" },
    Quote { text: "世界是你们的，也是我们的，但是归根结底是你们的。", source: "1957 年在莫斯科会见留学生时的讲话", kind: "讲话" },
    Quote { text: "虚心使人进步，骄傲使人落后。", source: "《中国共产党第八次全国代表大会开幕词》", kind: "讲话" },
    Quote { text: "自己动手，丰衣足食。", source: "大生产运动题词", kind: "讲话" },
    Quote { text: "为有牺牲多壮志，敢教日月换新天。", source: "《七律·到韶山》", kind: "诗词" },
    Quote { text: "无限风光在险峰。", source: "《七绝·为李进同志题所摄庐山仙人洞照》", kind: "诗词" },
    Quote { text: "世上无难事，只要肯登攀。", source: "《水调歌头·重上井冈山》", kind: "诗词" },
    Quote { text: "可上九天揽月，可下五洋捉鳖。", source: "《水调歌头·重上井冈山》", kind: "诗词" },
    Quote { text: "风雨送春归，飞雪迎春到。", source: "《卜算子·咏梅》", kind: "诗词" },
    Quote { text: "往事越千年，魏武挥鞭，东临碣石有遗篇。", source: "《浪淘沙·北戴河》", kind: "诗词" },
    Quote { text: "萧瑟秋风今又是，换了人间。", source: "《浪淘沙·北戴河》", kind: "诗词" },
    Quote { text: "大雨落幽燕，白浪滔天。", source: "《浪淘沙·北戴河》", kind: "诗词" },
    Quote { text: "歌未竟，东方白。", source: "《贺新郎·读史》", kind: "诗词" },
    Quote { text: "五帝三皇神圣事，骗了无涯过客。", source: "《贺新郎·读史》", kind: "诗词" },
    Quote { text: "有多少风流人物？盗跖庄屩流誉后，更陈王奋起挥黄钺。", source: "《贺新郎·读史》", kind: "诗词" },
    Quote { text: "虎踞龙盘今胜昔，天翻地覆慨而慷。", source: "《七律·人民解放军占领南京》", kind: "诗词" },
    Quote { text: "天若有情天亦老，人间正道是沧桑。", source: "《七律·人民解放军占领南京》", kind: "诗词" },
    Quote { text: "一从大地起风雷，便有精生白骨堆。", source: "《七律·和郭沫若同志》", kind: "诗词" },
    Quote { text: "僧是愚氓犹可训，妖为鬼蜮必成灾。", source: "《七律·和郭沫若同志》", kind: "诗词" },
    Quote { text: "金猴奋起千钧棒，玉宇澄清万里埃。", source: "《七律·和郭沫若同志》", kind: "诗词" },
    Quote { text: "今日欢呼孙大圣，只缘妖雾又重来。", source: "《七律·和郭沫若同志》", kind: "诗词" },
    Quote { text: "小小寰球，有几个苍蝇碰壁。", source: "《满江红·和郭沫若同志》", kind: "诗词" },
    Quote { text: "蚂蚁缘槐夸大国，蚍蜉撼树谈何易。", source: "《满江红·和郭沫若同志》", kind: "诗词" },
    Quote { text: "正西风落叶下长安，飞鸣镝。", source: "《满江红·和郭沫若同志》", kind: "诗词" },
    Quote { text: "四海翻腾云水怒，五洲震荡风雷激。", source: "《满江红·和郭沫若同志》", kind: "诗词" },
    Quote { text: "要扫除一切害人虫，全无敌。", source: "《满江红·和郭沫若同志》", kind: "诗词" },
    Quote { text: "别梦依稀咒逝川，故园三十二年前。", source: "《七律·到韶山》", kind: "诗词" },
    Quote { text: "红旗卷起农奴戟，黑手高悬霸主鞭。", source: "《七律·到韶山》", kind: "诗词" },
    Quote { text: "喜看稻菽千重浪，遍地英雄下夕烟。", source: "《七律·到韶山》", kind: "诗词" },
    Quote { text: "看万山红遍，层林尽染；漫江碧透，百舸争流。", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "鹰击长空，鱼翔浅底，万类霜天竞自由。", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "携来百侣曾游，忆往昔峥嵘岁月稠。", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "恰同学少年，风华正茂；书生意气，挥斥方遒。", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "指点江山，激扬文字，粪土当年万户侯。", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "曾记否，到中流击水，浪遏飞舟？", source: "《沁园春·长沙》", kind: "诗词" },
    Quote { text: "已是悬崖百丈冰，犹有花枝俏。", source: "《卜算子·咏梅》", kind: "诗词" },
    Quote { text: "俏也不争春，只把春来报。", source: "《卜算子·咏梅》", kind: "诗词" },
    Quote { text: "问讯吴刚何所有，吴刚捧出桂花酒。", source: "《蝶恋花·答李淑一》", kind: "诗词" },
    Quote { text: "寂寞嫦娥舒广袖，万里长空且为忠魂舞。", source: "《蝶恋花·答李淑一》", kind: "诗词" },
    Quote { text: "忽报人间曾伏虎，泪飞顿作倾盆雨。", source: "《蝶恋花·答李淑一》", kind: "诗词" },
    Quote { text: "北国风光，千里冰封，万里雪飘。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "望长城内外，惟余莽莽；大河上下，顿失滔滔。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "山舞银蛇，原驰蜡象，欲与天公试比高。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "须晴日，看红装素裹，分外妖娆。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "江山如此多娇，引无数英雄竞折腰。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "惜秦皇汉武，略输文采；唐宗宋祖，稍逊风骚。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "一代天骄，成吉思汗，只识弯弓射大雕。", source: "《沁园春·雪》", kind: "诗词" },
    Quote { text: "天高云淡，望断南飞雁。", source: "《清平乐·六盘山》", kind: "诗词" },
    Quote { text: "六盘山上高峰，红旗漫卷西风。", source: "《清平乐·六盘山》", kind: "诗词" },
    Quote { text: "今日长缨在手，何时缚住苍龙？", source: "《清平乐·六盘山》", kind: "诗词" },
    Quote { text: "雾满龙冈千嶂暗，齐声唤，前头捉了张辉瓒。", source: "《渔家傲·反第一次大“围剿”》", kind: "诗词" },
    Quote { text: "二十万军重入赣，风烟滚滚来天半。", source: "《渔家傲·反第一次大“围剿”》", kind: "诗词" },
    Quote { text: "唤起工农千百万，同心干，不周山下红旗乱。", source: "《渔家傲·反第一次大“围剿”》", kind: "诗词" },
    Quote { text: "山，倒海翻江卷巨澜。奔腾急，万马战犹酣。", source: "《十六字令三首》", kind: "诗词" },
    Quote { text: "山，刺破青天锷未残。天欲堕，赖以拄其间。", source: "《十六字令三首》", kind: "诗词" },
    Quote { text: "中华儿女多奇志，不爱红装爱武装。", source: "《七绝·为女民兵题照》", kind: "诗词" },
    Quote { text: "朝雾弥琼宇，征马嘶北风。", source: "《五律·张冠道中》", kind: "诗词" },
    Quote { text: "露湿尘难染，霜笼鸦不惊。", source: "《五律·张冠道中》", kind: "诗词" },
    Quote { text: "戎衣犹铁甲，须眉等银冰。", source: "《五律·张冠道中》", kind: "诗词" },
    Quote { text: "踟蹰张冠道，恍若塞上行。", source: "《五律·张冠道中》", kind: "诗词" },
    Quote { text: "九嶷山上白云飞，帝子乘风下翠微。", source: "《七律·答友人》", kind: "诗词" },
    Quote { text: "斑竹一枝千滴泪，红霞万朵百重衣。", source: "《七律·答友人》", kind: "诗词" },
    Quote { text: "洞庭波涌连天雪，长岛人歌动地诗。", source: "《七律·答友人》", kind: "诗词" },
    Quote { text: "我欲因之梦寥廓，芙蓉国里尽朝晖。", source: "《七律·答友人》", kind: "诗词" },
    Quote { text: "东方欲晓，莫道君行早。", source: "《清平乐·会昌》", kind: "诗词" },
    Quote { text: "踏遍青山人未老，风景这边独好。", source: "《清平乐·会昌》", kind: "诗词" },
    Quote { text: "会昌城外高峰，颠连直接东溟。", source: "《清平乐·会昌》", kind: "诗词" },
    Quote { text: "战士指看南粤，更加郁郁葱葱。", source: "《清平乐·会昌》", kind: "诗词" },
    Quote { text: "万里长江横渡，极目楚天舒。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "不管风吹浪打，胜似闲庭信步。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "子在川上曰：逝者如斯夫！", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "风樯动，龟蛇静，起宏图。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "一桥飞架南北，天堑变通途。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "更立西江石壁，截断巫山云雨，高峡出平湖。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "神女应无恙，当惊世界殊。", source: "《水调歌头·游泳》", kind: "诗词" },
    Quote { text: "西风烈，长空雁叫霜晨月。", source: "《忆秦娥·娄山关》", kind: "诗词" },
    Quote { text: "马蹄声碎，喇叭声咽。", source: "《忆秦娥·娄山关》", kind: "诗词" },
    Quote { text: "苍山如海，残阳如血。", source: "《忆秦娥·娄山关》", kind: "诗词" },
    Quote { text: "人生易老天难老，岁岁重阳。", source: "《采桑子·重阳》", kind: "诗词" },
    Quote { text: "寥廓江天万里霜。", source: "《采桑子·重阳》", kind: "诗词" },
    Quote { text: "雨后复斜阳，关山阵阵苍。", source: "《菩萨蛮·大柏地》", kind: "诗词" },
    Quote { text: "当年鏖战急，弹洞前村壁。", source: "《菩萨蛮·大柏地》", kind: "诗词" },
    Quote { text: "装点此关山，今朝更好看。", source: "《菩萨蛮·大柏地》", kind: "诗词" },
    Quote { text: "人民，只有人民，才是创造世界历史的动力。", source: "《论联合政府》", kind: "选集" },
    Quote { text: "调查就像十月怀胎，解决问题就像一朝分娩。", source: "《反对本本主义》", kind: "选集" },
    Quote { text: "谦虚使人进步，骄傲使人落后。", source: "中国共产党第八次全国代表大会开幕词", kind: "选集" },
    Quote { text: "政策和策略是党的生命。", source: "《目前形势和我们的任务》", kind: "选集" },
    Quote { text: "我们应当相信群众，我们应当相信党。", source: "《关于重庆谈判》", kind: "选集" },
    Quote { text: "丢掉幻想，准备斗争。", source: "《丢掉幻想，准备斗争》", kind: "选集" },
    Quote { text: "贪污和浪费是极大的犯罪。", source: "《我们的经济政策》", kind: "选集" },
    Quote { text: "一切群众的实际生活问题，都是我们应当注意的问题。", source: "《关心群众生活，注意工作方法》", kind: "选集" },
    Quote { text: "关心群众生活，注意工作方法。", source: "《关心群众生活，注意工作方法》", kind: "选集" },
];

pub fn quote_count() -> i32 { QUOTES.len() as i32 }

/// 按「一年中的第几天」取一条，保证同一天看到同一条、不同天有变化
pub fn quote_index_for_day(day_of_year: i32) -> i32 {
    if QUOTES.is_empty() { return 0; }
    let n = QUOTES.len() as i32;
    let d = ((day_of_year % n) + n) % n;
    d
}

// ---------------------------------------------------------------- 日期计算

/// 每月天数（不考虑闰年，2 月按 29 处理，用于纪念日取下一个日期时更宽松）
fn days_in_month(month: u32) -> u32 {
    match month {
        1 | 3 | 5 | 7 | 8 | 10 | 12 => 31,
        4 | 6 | 9 | 11 => 30,
        2 => 29,
        _ => 30,
    }
}

/// 闰年判断
fn is_leap(y: i32) -> bool {
    (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
}

/// 当年某月实际天数
fn days_in_month_of(year: i32, month: u32) -> u32 {
    match month {
        2 => if is_leap(year) { 29 } else { 28 },
        m => days_in_month(m),
    }
}

/// 把日期换算为「序号日」（Howard Hinnant 算法），用于求两个日期的天数差
fn to_days(y: i32, m: u32, d: u32) -> i64 {
    let y = if m <= 2 { y - 1 } else { y } as i64;
    let era = if y >= 0 { y } else { y - 399 } / 400;
    let yoe = y - era * 400;                                   // 0..399
    let m = m as i64;
    let d = d as i64;
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1; // 0..365
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;           // 0..146096
    era * 146097 + doe - 719468
}

/// 距离「今年（或明年）的这个月日」还有多少天。
/// 今天是 (ty, tm, td)；若今年纪念日已过，则算到明年。
pub fn days_until_next(m: u32, d: u32, ty: i32, tm: u32, td: u32) -> i32 {
    let today = to_days(ty, tm, td);

    // 今年的纪念日
    let day = d.min(days_in_month_of(ty, m));
    let this_year = to_days(ty, m, day);

    if this_year >= today {
        (this_year - today) as i32
    } else {
        let next_year = to_days(ty + 1, m, d.min(days_in_month_of(ty + 1, m)));
        (next_year - today) as i32
    }
}

/// 下一次纪念日所在的年份（若今年还没到，就是今年；否则明年）
pub fn next_year_for(m: u32, d: u32, ty: i32, tm: u32, td: u32) -> i32 {
    let today = to_days(ty, tm, td);
    let day = d.min(days_in_month_of(ty, m));
    if to_days(ty, m, day) >= today { ty } else { ty + 1 }
}

/// 距离该纪念日已经过去多少周年（不足一年返回 0）
pub fn years_since(ey: i32, em: u32, ed: u32, ty: i32, tm: u32, td: u32) -> i32 {
    let mut years = ty - ey;
    if (tm, td) < (em, ed) {
        years -= 1;
    }
    if years < 0 { 0 } else { years }
}


// ---------------------------------------------------------------- 农历换算

/// 1900-2100 年农历数据：低 4 位为闰月月份，其余位表示各月大小
const LUNAR_INFO: [u32; 201] = [
    0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
    0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
    0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
    0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
    0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
    0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
    0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
    0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
    0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
    0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x05ac0, 0x0ab60, 0x096d5, 0x092e0,
    0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
    0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
    0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
    0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
    0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
    0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
    0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
    0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
    0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
    0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
    0x0d520,
];

fn lunar_leap_month(y: i32) -> u32 {
    let idx = (y - 1900) as usize;
    if idx >= LUNAR_INFO.len() { 0 } else { LUNAR_INFO[idx] & 0xf }
}

fn lunar_leap_days(y: i32) -> u32 {
    if lunar_leap_month(y) == 0 { return 0; }
    let d = LUNAR_INFO[(y - 1900) as usize];
    if d & 0x10000 != 0 { 30 } else { 29 }
}

fn lunar_month_days(y: i32, m: u32) -> u32 {
    let d = LUNAR_INFO[(y - 1900) as usize];
    if d & (0x10000 >> m) != 0 { 30 } else { 29 }
}

fn lunar_year_days(y: i32) -> i64 {
    let d = LUNAR_INFO[(y - 1900) as usize];
    let mut sum: i64 = 348;
    for i in 0..12 {
        if d & (0x8000 >> i) != 0 { sum += 1; }
    }
    sum + lunar_leap_days(y) as i64
}

const CN_MONTH: [&str; 12] = [
    "正月", "二月", "三月", "四月", "五月", "六月",
    "七月", "八月", "九月", "十月", "冬月", "腊月",
];
const CN_DAY: [&str; 30] = [
    "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
    "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
    "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十",
];

/// 公历转农历文字：初一返回月名，其余返回「初三」「十六」这样的日名
pub fn lunar_text(y: i32, m: u32, d: u32) -> String {
    if !(1900..=2100).contains(&y) { return String::new(); }
    let mut offset = to_days(y, m, d) - to_days(1900, 1, 31);
    if offset < 0 { return String::new(); }

    let mut ly = 1900;
    loop {
        let yd = lunar_year_days(ly);
        if offset < yd { break; }
        offset -= yd;
        ly += 1;
        if ly > 2100 { return String::new(); }
    }

    let leap = lunar_leap_month(ly);
    let mut lm: u32 = 1;
    let mut is_leap = false;
    loop {
        let md: i64 = if is_leap { lunar_leap_days(ly) as i64 } else { lunar_month_days(ly, lm) as i64 };
        if offset < md { break; }
        offset -= md;

        if is_leap {
            is_leap = false;
            lm += 1;
        } else if leap > 0 && lm == leap {
            is_leap = true;     // 紧接着是闰月
        } else {
            lm += 1;
        }
        if lm > 12 { return String::new(); }
    }

    let day = offset as usize;
    if day == 0 {
        let base = CN_MONTH[(lm - 1) as usize];
        if is_leap { format!("闰{}", base) } else { base.to_string() }
    } else {
        CN_DAY.get(day).unwrap_or(&"").to_string()
    }
}

// ---------------------------------------------------------------- JNI 桥

type JNIEnv = *mut c_void;
type JString = *mut c_void;

const IDX_NEW_STRING_UTF: usize = 167;
const IDX_GET_STRING_UTF: usize = 169;
const IDX_RELEASE_STRING_UTF: usize = 170;

unsafe fn fn_ptr<T: Copy>(env: JNIEnv, idx: usize) -> T {
    let table = *(env as *mut *const *const usize);
    let p = *table.add(idx);
    std::mem::transmute_copy(&p)
}

/// 返回第 index 条事件的字段，用 `\u{1}` 分隔：
/// id, 年, 月, 日, 标题, 简介, 分类, 详情
#[no_mangle]
pub unsafe extern "system" fn Java_app_redmemory_NativeCore_eventAt(
    env: JNIEnv,
    _class: *mut c_void,
    index: i32,
) -> JString {
    let new_str: extern "system" fn(JNIEnv, *const c_char) -> JString =
        fn_ptr(env, IDX_NEW_STRING_UTF);

    let order = sorted_indices();
    let i = index as usize;
    if i >= order.len() {
        return std::ptr::null_mut();
    }
    let e = &EVENTS[order[i]];
    let line = format!(
        "{}\u{1}{}\u{1}{}\u{1}{}\u{1}{}\u{1}{}\u{1}{}\u{1}{}",
        e.id, e.date.0, e.date.1, e.date.2, e.title, e.summary, e.category, e.detail
    );
    match CString::new(line) {
        Ok(c) => new_str(env, c.as_ptr()),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_app_redmemory_NativeCore_eventCount(
    _env: JNIEnv,
    _class: *mut c_void,
) -> i32 {
    event_count()
}

/// 距离下一次纪念日的天数
#[no_mangle]
pub extern "system" fn Java_app_redmemory_NativeCore_daysUntil(
    _env: JNIEnv,
    _class: *mut c_void,
    month: i32,
    day: i32,
    ty: i32,
    tm: i32,
    td: i32,
) -> i32 {
    days_until_next(month as u32, day as u32, ty, tm as u32, td as u32)
}

/// 下一次纪念日所在年份
#[no_mangle]
pub extern "system" fn Java_app_redmemory_NativeCore_nextYear(
    _env: JNIEnv,
    _class: *mut c_void,
    month: i32,
    day: i32,
    ty: i32,
    tm: i32,
    td: i32,
) -> i32 {
    next_year_for(month as u32, day as u32, ty, tm as u32, td as u32)
}

/// 已过去多少周年
#[no_mangle]
pub extern "system" fn Java_app_redmemory_NativeCore_yearsSince(
    _env: JNIEnv,
    _class: *mut c_void,
    ey: i32,
    em: i32,
    ed: i32,
    ty: i32,
    tm: i32,
    td: i32,
) -> i32 {
    years_since(ey, em as u32, ed as u32, ty, tm as u32, td as u32)
}

// 让未使用的辅助函数不报警告
#[allow(dead_code)]
fn _unused(env: JNIEnv, s: JString) {
    unsafe {
        let get: extern "system" fn(JNIEnv, JString, *mut u8) -> *const c_char =
            fn_ptr(env, IDX_GET_STRING_UTF);
        let release: extern "system" fn(JNIEnv, JString, *const c_char) =
            fn_ptr(env, IDX_RELEASE_STRING_UTF);
        let p = get(env, s, std::ptr::null_mut());
        if !p.is_null() {
            let _ = CStr::from_ptr(p);
            release(env, s, p);
        }
    }
}


#[no_mangle]
pub extern "system" fn Java_app_redmemory_NativeCore_quoteCount(
    _env: JNIEnv,
    _class: *mut c_void,
) -> i32 {
    quote_count()
}

/// 返回 "正文\u{1}出处\u{1}类型"
#[no_mangle]
pub unsafe extern "system" fn Java_app_redmemory_NativeCore_quoteAt(
    env: JNIEnv,
    _class: *mut c_void,
    index: i32,
) -> JString {
    let new_str: extern "system" fn(JNIEnv, *const c_char) -> JString = fn_ptr(env, IDX_NEW_STRING_UTF);
    let i = index as usize;
    if i >= QUOTES.len() { return std::ptr::null_mut(); }
    let q = &QUOTES[i];
    let line = format!("{}\u{1}{}\u{1}{}", q.text, q.source, q.kind);
    match CString::new(line) {
        Ok(c) => new_str(env, c.as_ptr()),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_app_redmemory_NativeCore_quoteIndexOfDay(
    _env: JNIEnv,
    _class: *mut c_void,
    day_of_year: i32,
) -> i32 {
    quote_index_for_day(day_of_year)
}


#[no_mangle]
pub unsafe extern "system" fn Java_app_redmemory_NativeCore_lunarText(
    env: JNIEnv,
    _class: *mut c_void,
    y: i32,
    m: i32,
    d: i32,
) -> JString {
    let new_str: extern "system" fn(JNIEnv, *const c_char) -> JString = fn_ptr(env, IDX_NEW_STRING_UTF);
    let text = lunar_text(y, m as u32, d as u32);
    match CString::new(text) {
        Ok(c) => new_str(env, c.as_ptr()),
        Err(_) => std::ptr::null_mut(),
    }
}

// ---------------------------------------------------------------- 单元测试

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn countdown_same_year() {
        // 2026-09-30 距离 10-01 还有 1 天
        assert_eq!(days_until_next(10, 1, 2026, 9, 30), 1);
    }

    #[test]
    fn countdown_today_is_zero() {
        assert_eq!(days_until_next(10, 1, 2026, 10, 1), 0);
    }

    #[test]
    fn countdown_rolls_to_next_year() {
        // 2026-10-02 距离下一个 10-01 还有 364 天
        assert_eq!(days_until_next(10, 1, 2026, 10, 2), 364);
    }

    #[test]
    fn anniversary_years() {
        // 1949-10-01 到 2026-10-01 是 77 周年
        assert_eq!(years_since(1949, 10, 1, 2026, 10, 1), 77);
        // 2026-09-30 还未到，算 76 周年
        assert_eq!(years_since(1949, 10, 1, 2026, 9, 30), 76);
    }

    #[test]
    fn feb_29_event_handled() {
        // 2 月 29 日在平年按 28 日计算，不应 panic
        let d = days_until_next(2, 29, 2027, 2, 1);
        assert!(d > 0);
    }
}
