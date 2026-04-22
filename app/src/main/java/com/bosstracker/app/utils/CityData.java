package com.bosstracker.app.utils;

import java.util.LinkedHashMap;
import java.util.Map;

/** Boss直聘城市代码映射（常用城市） */
public class CityData {

    // displayName -> cityCode
    public static final Map<String, String> CITIES = new LinkedHashMap<>();

    static {
        CITIES.put("全国", "100010000");
        CITIES.put("北京", "101010100");
        CITIES.put("上海", "101020100");
        CITIES.put("广州", "101280100");
        CITIES.put("深圳", "101280600");
        CITIES.put("杭州", "101210100");
        CITIES.put("苏州", "101190400");
        CITIES.put("宁波", "101210400");
        CITIES.put("东莞", "101281600");
        CITIES.put("佛山", "101280800");
        CITIES.put("义乌", "101210900");
        CITIES.put("福州", "101230100");
        CITIES.put("厦门", "101230200");
        CITIES.put("成都", "101270100");
        CITIES.put("武汉", "101200100");
        CITIES.put("南京", "101190100");
        CITIES.put("天津", "101030100");
        CITIES.put("重庆", "101040100");
        CITIES.put("西安", "101110100");
        CITIES.put("郑州", "101180100");
        CITIES.put("青岛", "101120200");
        CITIES.put("济南", "101120100");
        CITIES.put("石家庄", "101070100");
        CITIES.put("无锡", "101190200");
        CITIES.put("温州", "101210700");
        CITIES.put("泉州", "101230400");
        CITIES.put("中山", "101281700");
        CITIES.put("珠海", "101280700");
        CITIES.put("汕头", "101280500");
    }

    public static String[] getDisplayNames() {
        return CITIES.keySet().toArray(new String[0]);
    }

    public static String getCode(String displayName) {
        return CITIES.getOrDefault(displayName, "100010000");
    }
}
