package com.tserp.channel.adapter.ali;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 1688 类目发布规则（alibaba.new.product.getSchema 的 bizData）解析结果。
 * 移植自 ec-kevinai/src/adapters/publish/1688-schema.ts。
 *
 * <p>叶子类目 → 全部类目属性(catProp) + 必填字段清单。全字段发布的地基：
 * 有了每个属性的 name(p-XXX)/label/是否必填/是否可自定义/候选值，就能按书目元数据逐一填。
 *
 * @author tserp
 */
public final class Ali1688Schema {

    private Ali1688Schema() {
    }

    /** 属性候选值。value 可能是数字或字符串。 */
    public record AttrOption(Object value, String text) {
    }

    /** 类目属性定义。 */
    public record PropDef(long propId, String name, String label, boolean required,
                          boolean customizable, List<AttrOption> options) {
    }

    /** 类目发布规则。 */
    public record CategorySchema(long catId, List<PropDef> catProps, List<String> requiredFieldIds,
                                 List<AttrOption> sendAddresses) {
        public List<PropDef> requiredCatProps() {
            return catProps.stream().filter(PropDef::required).toList();
        }
    }

    /**
     * 解析 getSchema 返回的 bizData（已 parse 成 JSONObject）。
     * 结构：{@code {data: {catProp:{fields:{dataSource:[{propertyId,name,label,required,customizable,dataSource:[{value,text}]}]}}, <fieldId>:{fields:{required}}}}}。
     */
    public static CategorySchema parse(long catId, JSONObject bizData) {
        JSONObject data = bizData == null ? null : bizData.getJSONObject("data");
        if (data == null) {
            return new CategorySchema(catId, List.of(), List.of(), List.of());
        }
        List<PropDef> catProps = parseProps(fieldDataSource(data, "catProp"));
        List<String> requiredFieldIds = new ArrayList<>();
        for (String key : data.keySet()) {
            JSONObject field = data.getJSONObject(key);
            JSONObject fields = field == null ? null : field.getJSONObject("fields");
            if (fields != null && fields.getBool("required", false)) {
                requiredFieldIds.add(key);
            }
        }
        return new CategorySchema(catId, catProps, requiredFieldIds, fieldOptions(data, "cbuSendAddress"));
    }

    /** 取某简单字段（如 cbuSendAddress 发货地址）的候选 [{value,text}]。 */
    private static List<AttrOption> fieldOptions(JSONObject data, String key) {
        List<AttrOption> out = new ArrayList<>();
        JSONArray ds = fieldDataSource(data, key);
        if (ds != null) {
            for (Object o : ds) {
                if (o instanceof JSONObject od && od.get("value") != null) {
                    out.add(new AttrOption(od.get("value"), od.getStr("text")));
                }
            }
        }
        return out;
    }

    private static JSONArray fieldDataSource(JSONObject data, String propKey) {
        JSONObject prop = data.getJSONObject(propKey);
        JSONObject fields = prop == null ? null : prop.getJSONObject("fields");
        return fields == null ? null : fields.getJSONArray("dataSource");
    }

    private static List<PropDef> parseProps(JSONArray dataSource) {
        List<PropDef> out = new ArrayList<>();
        if (dataSource == null) {
            return out;
        }
        for (Object o : dataSource) {
            if (!(o instanceof JSONObject p)) {
                continue;
            }
            Long propId = p.getLong("propertyId");
            if (propId == null) {
                continue;
            }
            List<AttrOption> options = new ArrayList<>();
            JSONArray opts = p.getJSONArray("dataSource");
            if (opts != null) {
                for (Object oo : opts) {
                    if (oo instanceof JSONObject od && od.get("value") != null) {
                        options.add(new AttrOption(od.get("value"), od.getStr("text")));
                    }
                }
            }
            out.add(new PropDef(
                    propId,
                    p.getStr("name", "p-" + propId),
                    p.getStr("label", ""),
                    p.getBool("required", false),
                    p.getBool("customizable", false),
                    options));
        }
        return out;
    }
}
