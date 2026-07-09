-- 1688（阿里巴巴）店铺：真实开放平台接入。默认停用，
-- 在渠道店铺页填 appKey/appSecret 并完成 OAuth 授权后置 enabled=1。
INSERT INTO channel_shop (channel, shop_name, enabled) VALUES
  ('ALIBABA_1688', '1688店铺', 0);
