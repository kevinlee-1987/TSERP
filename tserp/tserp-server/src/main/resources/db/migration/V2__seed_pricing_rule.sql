-- 默认全局定价规则（03 文档 6.1 默认值），品相系数与 ConditionGrade 枚举一一对应
INSERT INTO pricing_rule (scope, scope_value, grade_factors, buy_factor, floor_price, rare_onsale_threshold, enabled)
VALUES ('global', NULL,
        '{"NEW":1.20,"P10":1.10,"P9":1.00,"P8":0.85,"P7":0.70,"P6":0.50}',
        0.30, 3.00, 5, 1);
