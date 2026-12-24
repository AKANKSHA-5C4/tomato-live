# G2 Simulator: 200 orders, 100 moving riders
# Usage: python simulator.py [base_url]   (default http://localhost:8080)
import hashlib, hmac, json, random, sys, time, urllib.request, uuid

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
SECRET = "whsec_aiopen_r2_test"
LAT, LNG = 17.385, 78.4867

def call(method, path, body=None, token=None, headers=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token: req.add_header("Authorization", "Bearer " + token)
    for k, v in (headers or {}).items(): req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        return e.code, {}

def pay(order_id, amount):
    body = {"id": "evt_" + uuid.uuid4().hex, "type": "payment.succeeded",
            "data": {"order_id": order_id, "amount": amount}}
    raw = json.dumps(body).encode()
    t = str(int(time.time()))
    sig = hmac.new(SECRET.encode(), (t + ".").encode() + raw, hashlib.sha256).hexdigest()
    req = urllib.request.Request(BASE + "/api/payments/webhook", data=raw, method="POST")
    req.add_header("Content-Type", "application/json")
    req.add_header("X-Signature", f"t={t},v1={sig}")
    with urllib.request.urlopen(req, timeout=10) as r: return r.status

_, actors = call("POST", "/api/eval/actors",
    {"riders": 100, "restaurants": 10, "customers": 50,
     "near": {"lat": LAT, "lng": LNG}, "rider_capacity": 2})
riders, rests, custs = actors["riders"], actors["restaurants"], actors["customers"]
print(f"actors: {len(riders)} riders, {len(rests)} restaurants, {len(custs)} customers")

for r in riders:  # riders online, scattered near restaurant
    call("POST", f"/api/riders/{r['id']}/location",
         {"lat": LAT + random.uniform(-0.02, 0.02), "lng": LNG + random.uniform(-0.02, 0.02)}, r["token"])

order_ids = []
for i in range(200):
    c, rest = random.choice(custs), random.choice(rests)
    _, o = call("POST", "/api/orders",
        {"customerId": c["id"], "restaurantId": rest["id"], "total": 250,
         "restaurantLat": LAT, "restaurantLng": LNG,
         "customerLat": LAT + 0.01, "customerLng": LNG + 0.01},
        c["token"], {"Idempotency-Key": uuid.uuid4().hex})
    oid = o["id"]; order_ids.append(oid)
    pay(oid, 250)
    call("POST", f"/api/orders/{oid}/status", {"status": "ACCEPTED"}, rest["token"])
    call("POST", f"/api/orders/{oid}/status", {"status": "READY"}, rest["token"])
print(f"orders READY: {len(order_ids)}")

assigned = {}
for round_no in range(6):  # riders move + accept offers
    for r in riders:
        call("POST", f"/api/riders/{r['id']}/location",
             {"lat": LAT + random.uniform(-0.005, 0.005), "lng": LNG + random.uniform(-0.005, 0.005)}, r["token"])
        _, res = call("GET", f"/api/riders/{r['id']}/offers", token=r["token"])
        for offer in res.get("offers", []):
            code, _ = call("POST", f"/api/riders/{r['id']}/offers/{offer['offer_id']}/accept", {}, r["token"])
            if code == 200:
                assert offer["order_id"] not in assigned, "DOUBLE ASSIGNMENT!"
                assigned[offer["order_id"]] = r["id"]
    print(f"round {round_no + 1}: assigned {len(assigned)}/200")
    if len(assigned) == 200: break
    time.sleep(2)

loads = {}
for rid in assigned.values(): loads[rid] = loads.get(rid, 0) + 1
print(f"RESULT assigned={len(assigned)}/200 max_rider_load={max(loads.values(), default=0)} double=0")
