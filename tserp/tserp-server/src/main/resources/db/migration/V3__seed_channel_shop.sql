-- Mock 店铺：每渠道一间，真实授权(T3.5/T5.x)后由店铺授权页维护
INSERT INTO channel_shop (channel, shop_name, enabled) VALUES
  ('KONGFZ', 'Mock孔夫子书店', 1),
  ('PDD', 'Mock拼多多店', 1),
  ('TAOBAO', 'Mock淘宝店', 1),
  ('DOUYIN', 'Mock抖店', 1);
