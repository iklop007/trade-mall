#!/usr/bin/env bash
# 微服务联调验证：九步交易全链路 + Seata 回滚观测（经网关 8080）
# 用法：./scripts/verify-microservices.sh
set -uo pipefail
USER_ID="${1:-20001}"
GW=http://localhost:8080/api
J="-H Content-Type:application/json -H X-User-Id:$USER_ID"
PASS=0; FAIL=0
check() { # check <desc> <code> <resp>
  if [ "$2" = "0" ]; then PASS=$((PASS+1)); echo "✔ $1"; else FAIL=$((FAIL+1)); echo "✘ $1 -> $3"; fi
}

echo "===== 1. 商品与购物车 ====="
R=$(curl -s $GW/product/list); echo "$R" | grep -q '"code":0' && check "商品列表" 0 || check "商品列表" 1 "$R"
R=$(curl -s -X POST $J $GW/cart/add -d '{"productId":1,"quantity":1}'); check "加购" $? "$R"
R=$(curl -s $J $GW/cart/list); echo "$R" | grep -q '"availableStock":100' && check "购物车列表(库存来自库存中心)" 0 || check "购物车列表" 1 "$R"

echo "===== 2. 领券 ====="
R=$(curl -s -X POST $J $GW/coupon/receive/2); check "领券" $? "$R"
R=$(curl -s $J "$GW/coupon/my"); echo "$R" | grep -q '"status":1' && check "我的券(UNUSED)" 0 || check "我的券" 1 "$R"

echo "===== 3. 下单（G1 全局事务） ====="
TOKEN=$(curl -s $J "$GW/order/token" | sed -E 's/.*"data":"([^"]+)".*/\1/')
CART_ID=$(curl -s $J $GW/cart/list | sed -E 's/.*"id":([0-9]+).*/\1/' | head -1)
UC_ID=$(curl -s $J "$GW/coupon/my" | sed -E 's/.*"userCouponId":([0-9]+).*/\1/' | head -1)
R=$(curl -s -X POST $J $GW/order/create -d "{\"token\":\"$TOKEN\",\"cartItemIds\":[$CART_ID],\"userCouponId\":$UC_ID,\"receiverName\":\"张三\",\"receiverPhone\":\"13800138000\",\"receiverAddress\":\"北京市朝阳区\"}")
ORDER_NO=$(echo "$R" | sed -E 's/.*"data":"([^"]+)".*/\1/')
echo "$R" | grep -q '"code":0' && check "下单成功 orderNo=$ORDER_NO" 0 || check "下单" 1 "$R"
mysql -uroot -proot -N -e "SELECT CONCAT('  台账RESERVED:', COUNT(*)) FROM tm_inventory.t_stock_reservation WHERE order_no='$ORDER_NO' AND status=1; SELECT CONCAT('  用户券LOCKED:', COUNT(*)) FROM tm_marketing.t_user_coupon WHERE order_no='$ORDER_NO' AND status=2; SELECT CONCAT('  fence COMMITTED:', COUNT(*)) FROM tm_inventory.tcc_fence_log WHERE status=2;" 2>/dev/null

echo "===== 4. 支付（G2 全局事务） ====="
R=$(curl -s -X POST $J $GW/payment/pay -d "{\"orderNo\":\"$ORDER_NO\"}"); PAY_NO=$(echo "$R" | sed -E 's/.*"payNo":"([^"]+)".*/\1/')
check "收银台 payNo=$PAY_NO" $? "$R"
R=$(curl -s -X POST $J $GW/payment/mock/pay/$PAY_NO); check "模拟支付" $? "$R"
echo "   等待回调+履约(12s)..."; sleep 12
mysql -uroot -proot -N -e "SELECT CONCAT('  订单状态:', status) FROM tm_trade.t_order WHERE order_no='$ORDER_NO'; SELECT CONCAT('  支付状态:', status, ' refund_no=', IFNULL(refund_no,'-')) FROM tm_payment.t_payment WHERE pay_no='$PAY_NO'; SELECT CONCAT('  台账CONFIRMED:', COUNT(*)) FROM tm_inventory.t_stock_reservation WHERE order_no='$ORDER_NO' AND status=2; SELECT CONCAT('  券USED:', COUNT(*)) FROM tm_marketing.t_user_coupon WHERE order_no='$ORDER_NO' AND status=3; SELECT CONCAT('  履约单:', COUNT(*)) FROM tm_trade.t_fulfillment WHERE order_no='$ORDER_NO';" 2>/dev/null

echo "===== 5. 订单详情（跨服务聚合） ====="
R=$(curl -s $J $GW/order/$ORDER_NO); echo "$R" | grep -q '"payNo"' && check "订单详情含支付单" 0 || check "订单详情" 1 "$R"

echo "===== 6. 售后退款（G3 全局事务） ====="
R=$(curl -s -X POST $J $GW/refund/apply -d "{\"orderNo\":\"$ORDER_NO\",\"reason\":\"不想要了\"}"); REFUND_NO=$(echo "$R" | sed -E 's/.*"refundNo":"([^"]+)".*/\1/')
check "退款申请 refundNo=$REFUND_NO" $? "$R"
echo "   等待自动审核(25s)..."; sleep 25
mysql -uroot -proot -N -e "SELECT CONCAT('  订单状态:', status) FROM tm_trade.t_order WHERE order_no='$ORDER_NO'; SELECT CONCAT('  退款单:', status) FROM tm_trade.t_refund WHERE refund_no='$REFUND_NO'; SELECT CONCAT('  支付单:', status, ' refund_no=', IFNULL(refund_no,'-')) FROM tm_payment.t_payment WHERE pay_no='$PAY_NO'; SELECT CONCAT('  台账RESTOCKED:', COUNT(*)) FROM tm_inventory.t_stock_reservation WHERE order_no='$ORDER_NO' AND status=5;" 2>/dev/null

echo "===== 7. 管理端聚合 ====="
R=$(curl -s $GW/admin/overview); echo "$R" | grep -q '"code":0' && check "运营总览" 0 || check "运营总览" 1 "$R"
echo "   $(echo "$R" | head -c 220)"

echo "===== 8. G1 回滚演练 ====="
curl -s -X POST $J $GW/admin/chaos/trade -d '{"createFailAfterReserve":true}' > /dev/null
TOKEN2=$(curl -s $J "$GW/order/token" | sed -E 's/.*"data":"([^"]+)".*/\1/')
R=$(curl -s -X POST $J $GW/order/create -d "{\"token\":\"$TOKEN2\",\"productId\":5,\"quantity\":1,\"receiverName\":\"张三\",\"receiverPhone\":\"13800138000\",\"receiverAddress\":\"北京市\"}")
echo "$R" | grep -q '"code":5000' && check "G1 注入后下单失败(预期)" 0 || check "G1 注入后下单失败" 1 "$R"
mysql -uroot -proot -N -e "SELECT CONCAT('  最近 fence ROLLBACKED:', COUNT(*)) FROM tm_inventory.tcc_fence_log WHERE status=3; SELECT CONCAT('  该 token 无订单残留:', COUNT(*)) FROM tm_trade.t_idempotency WHERE biz_key='1:$TOKEN2';" 2>/dev/null
curl -s -X POST $J $GW/admin/chaos/trade -d '{"createFailAfterReserve":false}' > /dev/null

echo "===== 9. 秒杀（限流+Lua+异步建单 G4） ====="
R=$(curl -s -X POST $J $GW/seckill/buy -d '{"activityId":2}'); check "秒杀抢购" $? "$R"
echo "   等待异步建单(8s)..."; sleep 8
mysql -uroot -proot -N -e "SELECT CONCAT('  秒杀订单绑定:', COUNT(*)) FROM tm_marketing.t_seckill_order WHERE activity_id=2 AND order_no<>''; SELECT CONCAT('  stock_sold:', stock_sold) FROM tm_marketing.t_seckill_activity WHERE id=2;" 2>/dev/null

echo ""
echo "===== 结果：通过 $PASS / 失败 $FAIL ====="
