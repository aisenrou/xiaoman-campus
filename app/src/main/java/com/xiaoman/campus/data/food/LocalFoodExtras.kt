package com.xiaoman.campus.data.food

import com.xiaoman.campus.data.model.FoodItem
import com.xiaoman.campus.data.model.FoodNutrients

/**
 * 本地扩充食物库。
 * 基础食物来自 foods.json / brand_foods.json；这里按常见做法和份量生成约 2000+ 个可搜索条目。
 * 数值是按类别估算的本地参考值，标签里标了“估算”，不作为医学或营养处方。
 */
object LocalFoodExtras {

    private fun names(raw: String): List<String> =
        raw.split('、').map { it.trim() }.filter { it.isNotBlank() }

    private val dishNames = names(
        "红烧肉、糖醋排骨、宫保鸡丁、鱼香肉丝、回锅肉、麻婆豆腐、西红柿炒蛋、青椒肉丝、" +
            "土豆烧牛肉、可乐鸡翅、辣子鸡、水煮肉片、水煮鱼、酸菜鱼、糖醋里脊、京酱肉丝、" +
            "木须肉、干煸四季豆、地三鲜、红烧茄子、鱼香茄子、肉末茄子、蒜苔炒肉、芹菜炒肉、" +
            "洋葱炒蛋、韭菜炒蛋、黄瓜炒蛋、木耳炒肉、香菇滑鸡、黄焖鸡、大盘鸡、椒盐鸡块、" +
            "炸鸡排、鸡米花、烤鸡腿、卤鸡腿、卤肉饭、红烧牛肉、番茄牛腩、萝卜炖牛腩、" +
            "土豆炖牛肉、孜然牛肉、黑椒牛柳、红烧排骨、蒜香排骨、粉蒸肉、梅菜扣肉、锅包肉、" +
            "溜肉段、小炒肉、农家小炒肉、肉末粉丝、蚂蚁上树、炒河虾、油焖大虾、香辣虾、" +
            "清蒸鲈鱼、红烧带鱼、糖醋鱼、酸汤肥牛、金针肥牛、毛血旺、水煮毛肚、冒菜"
    )

    private val vegetableNames = names(
        "清炒西兰花、蒜蓉西兰花、清炒油麦菜、蒜蓉生菜、清炒菠菜、醋溜白菜、手撕包菜、" +
            "干锅花菜、清炒花菜、清炒土豆丝、酸辣土豆丝、青椒土豆丝、地三鲜、红烧冬瓜、" +
            "清炒冬瓜、蒜蓉丝瓜、清炒丝瓜、清炒苦瓜、凉拌黄瓜、拍黄瓜、凉拌木耳、清炒木耳、" +
            "清炒山药、木耳山药、清炒莲藕、凉拌莲藕、清炒荷兰豆、清炒四季豆、干煸豆角、" +
            "清炒豆芽、韭菜炒豆芽、番茄炒蛋、青椒炒蛋、蒸南瓜、清炒南瓜、蒸红薯、蒸紫薯、" +
            "清炒莴笋、清炒芦笋、凉拌海带丝"
    )

    private val fruitNames = names(
        "苹果、香蕉、橙子、橘子、柚子、梨、桃子、葡萄、提子、草莓、蓝莓、树莓、樱桃、" +
            "西瓜、哈密瓜、香瓜、甜瓜、火龙果、芒果、菠萝、猕猴桃、百香果、石榴、" +
            "柠檬、青提、红提、冬枣、红枣、枇杷、山楂、杨梅、荔枝、龙眼、椰子、木瓜、" +
            "牛油果、圣女果、小番茄、甘蔗、桑葚"
    )

    private val stapleNames = names(
        "白米饭、糙米饭、杂粮饭、蛋炒饭、扬州炒饭、牛肉炒饭、鸡腿饭、卤肉饭、咖喱饭、" +
            "盖浇饭、黄焖鸡米饭、煲仔饭、石锅拌饭、寿司、紫菜包饭、馒头、花卷、杂粮馒头、" +
            "包子、水饺、蒸饺、馄饨、面条、牛肉面、拉面、刀削面、炸酱面、热干面、意面、" +
            "米粉、米线、河粉、凉皮、粥"
    )

    private val breakfastNames = names(
        "煎饼果子、鸡蛋灌饼、手抓饼、烤冷面、肉夹馍、鸡蛋汉堡、三明治、火腿三明治、" +
            "金枪鱼三明治、吐司、全麦吐司、黄油面包、牛角包、蛋挞、油条、油饼、麻团、" +
            "豆浆、无糖豆浆、豆腐脑、小笼包、灌汤包、烧麦、茶叶蛋、水煮蛋、煎蛋、荷包蛋、" +
            "燕麦粥、小米粥、南瓜粥、八宝粥、白粥、皮蛋瘦肉粥、牛奶、酸奶、燕麦奶、" +
            "玉米、蒸红薯、蒸山药、饭团、蛋包饭、华夫饼、松饼、肠粉、糯米饭、鸡蛋饼、" +
            "土豆饼、南瓜饼、杂粮煎饼"
    )

    private val snackNames = names(
        "薯片、薯条、锅巴、虾条、爆米花、辣条、豆干、卤蛋、鸡爪、鸭脖、鸭翅、烤肠、" +
            "热狗、关东煮、鱼豆腐、鱼丸、牛肉丸、鸡肉丸、蟹棒、烤面筋、烤年糕、炸鸡柳、" +
            "鸡米花、鸡排、鸡块、洋葱圈、春卷、炸串、羊肉串、烤韭菜、烤金针菇、烤茄子、" +
            "臭豆腐、炸豆腐、铁板豆腐、章鱼小丸子、鸡蛋仔、华夫饼、甜甜圈、泡芙、蛋糕、" +
            "慕斯、布丁、蛋挞、曲奇、饼干、威化、巧克力、糖果、果冻、冰淇淋、雪糕、" +
            "冰粉、凉糕、绿豆糕、桂花糕、麻薯、糯米糍、肉松小贝"
    )

    private val drinkNames = names(
        "矿泉水、苏打水、气泡水、无糖可乐、可乐、雪碧、橙汁、苹果汁、葡萄汁、" +
            "西瓜汁、椰汁、酸奶、乳酸菌饮料、豆奶、燕麦奶、纯牛奶、低脂牛奶、咖啡、" +
            "美式咖啡、拿铁、生椰拿铁、厚乳拿铁、摩卡、卡布奇诺、珍珠奶茶、芋圆奶茶、" +
            "杨枝甘露、柠檬茶、冰红茶、绿茶、乌龙茶、茉莉花茶、蜂蜜柚子茶、酸梅汤、" +
            "绿豆汤、银耳汤、红枣枸杞茶、红糖姜茶、热可可、奶茶三兄弟、水果茶、奶昔、" +
            "冰沙、无糖茶、椰子水、运动饮料、能量饮料、啤酒、果酒、米酒"
    )

    private val soupNames = names(
        "紫菜蛋花汤、番茄蛋汤、西红柿鸡蛋汤、冬瓜排骨汤、玉米排骨汤、萝卜排骨汤、" +
            "海带排骨汤、山药排骨汤、莲藕排骨汤、老鸭汤、鸡汤、乌鸡汤、菌菇汤、" +
            "金针菇肥牛汤、酸辣汤、胡辣汤、疙瘩汤、南瓜汤、奶油蘑菇汤、味噌汤、" +
            "蔬菜汤、罗宋汤、牛肉汤、羊肉汤、鱼头豆腐汤、豆腐汤、丝瓜蛋汤、菠菜蛋汤、" +
            "青菜豆腐汤、银耳莲子汤"
    )

    private val regionalNames = names(
        "北京炸酱面、天津煎饼果子、上海生煎、小笼包、重庆小面、重庆火锅、四川冒菜、" +
            "成都担担面、夫妻肺片、广东肠粉、虾饺、烧卖、叉烧包、煲仔饭、潮汕牛肉丸、" +
            "广西螺蛳粉、桂林米粉、云南过桥米线、汽锅鸡、贵州酸汤鱼、湖南米粉、" +
            "剁椒鱼头、湖北热干面、河南烩面、胡辣汤、山东煎饼、东北锅包肉、地三鲜、" +
            "猪肉炖粉条、陕西肉夹馍、凉皮、biangbiang面、羊肉泡馍、新疆大盘鸡、" +
            "手抓饭、烤包子、兰州牛肉面、宁夏羊肉臊子面、西藏酥油茶"
    )

    private data class Category(
        val label: String,
        val unit: String,
        val serving: Int,
        val nutrients: FoodNutrients
    )

    private val dishCat = Category("食堂荤菜", "份", 300, FoodNutrients(180.0, 12.0, 11.0, 9.0, 2.0, 250.0, 1.0, 20.0, 8.0, 0.8, 0.08, 0.1, 25.0, 1.4, 1.2, 220.0))
    private val vegCat = Category("食堂素菜", "份", 220, FoodNutrients(72.0, 3.2, 4.0, 7.0, 2.5, 180.0, 2.2, 180.0, 30.0, 1.2, 0.08, 0.1, 55.0, 1.2, 0.5, 280.0))
    private val fruitCat = Category("水果", "份", 200, FoodNutrients(55.0, 0.6, 0.2, 13.0, 9.0, 2.0, 2.0, 25.0, 25.0, 0.5, 0.03, 0.03, 15.0, 0.4, 0.2, 160.0))
    private val stapleCat = Category("主食", "份", 250, FoodNutrients(150.0, 4.0, 2.5, 28.0, 1.5, 120.0, 0.8, 5.0, 1.0, 0.2, 0.08, 0.04, 20.0, 0.8, 0.7, 100.0))
    private val breakfastCat = Category("早餐", "份", 200, FoodNutrients(220.0, 7.0, 8.0, 29.0, 4.0, 280.0, 1.2, 35.0, 2.0, 0.6, 0.1, 0.1, 40.0, 1.2, 1.0, 150.0))
    private val snackCat = Category("零食甜品", "份", 100, FoodNutrients(420.0, 5.0, 18.0, 58.0, 27.0, 300.0, 1.5, 30.0, 1.0, 1.5, 0.1, 0.1, 30.0, 1.0, 0.8, 140.0))
    private val drinkCat = Category("饮品", "杯", 500, FoodNutrients(50.0, 1.0, 1.5, 9.0, 8.0, 30.0, 0.2, 15.0, 3.0, 0.1, 0.02, 0.06, 25.0, 0.2, 0.2, 80.0))
    private val soupCat = Category("汤粥", "碗", 300, FoodNutrients(48.0, 2.5, 1.8, 6.0, 1.5, 220.0, 0.8, 25.0, 2.0, 0.3, 0.03, 0.04, 25.0, 0.5, 0.4, 120.0))
    private val regionalCat = Category("快餐外卖", "份", 350, FoodNutrients(175.0, 9.0, 9.0, 15.0, 3.0, 300.0, 1.0, 20.0, 5.0, 0.5, 0.1, 0.1, 35.0, 1.5, 1.3, 200.0))

    private data class Group(
        val names: List<String>,
        val category: Category,
        val suffixes: List<String>
    )

    private fun variantFactor(suffix: String): Double = when {
        suffix.contains("外卖") -> 1.15
        suffix.contains("大份") -> 1.18
        suffix.contains("小份") -> 0.82
        suffix.contains("香辣") || suffix.contains("红烧") || suffix.contains("干锅") -> 1.12
        suffix.contains("清蒸") || suffix.contains("清炒") -> 0.92
        suffix.contains("食堂") || suffix.contains("家常") -> 1.0
        else -> 1.0
    }

    fun build(): List<FoodItem> {
        val groups = listOf(
            Group(
                dishNames, dishCat,
                listOf("", "（食堂）", "（外卖）", "（家常）", "（小份）", "（大份）", "（香辣）", "（红烧）", "（清蒸）", "（蒜蓉）", "（干锅）", "（酸辣）")
            ),
            Group(
                vegetableNames, vegCat,
                listOf("", "（食堂）", "（清炒）", "（蒜蓉）", "（凉拌）", "（干锅）", "（小份）", "（大份）")
            ),
            Group(fruitNames, fruitCat, listOf("", "（小份）", "（大份）", "（果切）")),
            Group(stapleNames, stapleCat, listOf("", "（小份）", "（大份）", "（食堂）")),
            Group(breakfastNames, breakfastCat, listOf("", "（小份）", "（大份）", "（食堂）")),
            Group(snackNames, snackCat, listOf("", "（小份）", "（大份）", "（分享装）")),
            Group(drinkNames, drinkCat, listOf("", "（大杯）", "（小杯）")),
            Group(soupNames, soupCat, listOf("", "（小碗）", "（大碗）")),
            Group(regionalNames, regionalCat, listOf("", "（食堂）", "（外卖）", "（小份）"))
        )
        val result = mutableListOf<FoodItem>()
        var id = 0
        groups.forEach { group ->
            group.names.distinct().forEach { base ->
                group.suffixes.forEach { suffix ->
                    val name = base + suffix
                    val factor = variantFactor(suffix)
                    val n = group.category.nutrients
                    result.add(
                        FoodItem(
                            id = "gen-${id++}",
                            name = name,
                            aliases = if (suffix.isBlank()) emptyList() else listOf(base),
                            category = group.category.label,
                            unit = group.category.unit,
                            servingGrams = group.category.serving,
                            per100g = FoodNutrients(
                                n.kcal * factor, n.protein * factor, n.fat * factor, n.carbs * factor,
                                n.sugar * factor, n.sodium * factor, n.fiber * factor, n.va * factor,
                                n.vc * factor, n.ve * factor, n.vb1 * factor, n.vb2 * factor,
                                n.calcium * factor, n.iron * factor, n.zinc * factor, n.potassium * factor
                            ),
                            tags = listOf("扩充库", "估算")
                        )
                    )
                }
            }
        }
        return result
    }
}
