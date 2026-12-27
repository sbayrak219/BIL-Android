"""Independent BIL paper worker. Public GET endpoints only; no real orders."""
import argparse, datetime, fcntl, json, math, os, sqlite3, time, urllib.request, urllib.error, unittest
PAIRS=("BTC_TRY","ETH_TRY","BNB_TRY","SOL_TRY","XRP_TRY")
FEE=.002; SLIP=.0005
def get(url):
    req=urllib.request.Request(url,headers={"Accept":"application/json","User-Agent":"BIL-Paper/1.0"})
    with urllib.request.urlopen(req,timeout=8) as r: raw=r.read(4000001)
    if len(raw)>4000000: raise ValueError("response size")
    obj=json.loads(raw)
    if isinstance(obj,dict) and "code" in obj:
        if obj["code"]!=0: raise ValueError("API error")
        return obj["data"]
    return obj
def catalog():
    rows=get("https://www.binance.tr/open/v1/common/symbols")["list"]
    return {r["symbol"]:r["type"] for r in rows if r.get("symbol") in PAIRS and r.get("type") in (1,3) and r.get("spotTradingEnable")==1 and "MARKET" in r.get("orderTypes",[])}
def quote(symbol,kind):
    if symbol not in PAIRS or kind not in (1,3): raise ValueError("pair")
    host="https://api.binance.me" if kind==1 else "https://cloudme-tr.2meta.app"
    name=symbol.replace("_","") if kind==1 else symbol
    rows=get(host+"/api/v1/klines?symbol="+name+"&interval=1m&limit=60")
    now=int(time.time()*1000); last=0; closed=[]; bar=0
    for r in rows:
        t=int(r[0]); end=int(r[6]); p=float(r[4])
        if t<=last or t>now+5000 or end<t or not math.isfinite(p) or p<=0: raise ValueError("candle")
        if last and t-last!=60000: closed=[]
        last=t
        if end<now: closed.append(p);bar=t
    if len(closed)<21 or now-last>120000 or now-bar>180000: raise ValueError("stale candles")
    b=get(host+("/api/v3/depth" if kind==1 else "/api/v1/depth")+"?symbol="+name+"&limit=5")
    bid=float(b["bids"][0][0]);ask=float(b["asks"][0][0])
    if not (math.isfinite(bid) and math.isfinite(ask) and 0<bid<=ask): raise ValueError("book")
    return closed,bar,bid,ask
def cross(c):
    return len(c)>=21 and sum(c[-5:])/5>sum(c[-20:])/20 and sum(c[-6:-1])/5<=sum(c[-21:-1])/20
def fresh():
    return dict(cash=50000.,qty=0.,cost=0.,symbol="",last_bar=0,entry=0,peak=50000.,high=0.,buys=0,sells=0,net=0.,fees=0.,locked=False,last_action="NONE")
def tick(s,symbol,c,bar,bid,ask,now):
    if s["locked"]:return "RISK_LOCK"
    if len(c)<21 or any(not math.isfinite(x) or x<=0 for x in c) or not (math.isfinite(bid) and math.isfinite(ask) and 0<bid<=ask):return "INVALID_DATA"
    if s["symbol"] and s["symbol"]!=symbol:return "OTHER_POSITION"
    if s["qty"]:
        gross=s["qty"]*bid*(1-SLIP);proceeds=gross*(1-FEE)
        equity=s["cash"]+proceeds;s["peak"]=max(s["peak"],equity)
        net=proceeds/s["cost"]-1;s["high"]=max(s["high"],net)
        reason=""
        if equity<=s["peak"]*.97:s["locked"]=True;reason="RISK"
        elif net<=-.015:reason="STOP"
        elif net>=.025:reason="TARGET"
        elif s["high"]>=.004 and net<=s["high"]*.5:reason="TRAIL"
        elif now-s["entry"]>=900:reason="TIME"
        elif sum(c[-5:])/5<sum(c[-20:])/20:reason="TREND"
        if not reason:return "HOLD"
        s["fees"]+=gross*FEE;s["net"]+=proceeds-s["cost"];s["cash"]+=proceeds;s["qty"]=s["cost"]=s["high"]=0.;s["symbol"]="";s["sells"]+=1;s["last_bar"]=bar
        s["last_action"]=symbol+" PAPER_SELL "+reason
        return s["last_action"]
    if bar<=s["last_bar"]:return "ALREADY_PROCESSED"
    if not cross(c):return "NO_CROSS"
    if (ask-bid)/bid>.002:return "SPREAD_TOO_WIDE"
    if s["cash"]<100:return "PAPER_CASH_LOW"
    amount=min(s["cash"]*.10,5000.)
    s["qty"]=amount*(1-FEE)/(ask*(1+SLIP));s["fees"]+=amount*FEE;s["cash"]-=amount;s["cost"]=amount;s["symbol"]=symbol;s["entry"]=now;s["last_bar"]=bar;s["high"]=0.;s["buys"]+=1;s["last_action"]=symbol+" PAPER_BUY"
    return s["last_action"]
def emit(x):print(json.dumps(x,allow_nan=False),flush=True)
def scan(pairs,s,db=None,probe=False):
    ok=0
    for symbol,kind in pairs.items():
        if not probe and s["symbol"] and symbol!=s["symbol"]:continue
        try:c,bar,bid,ask=quote(symbol,kind)
        except urllib.error.HTTPError as ex:
            if ex.code in (418,429):raise
            emit({"symbol":symbol,"error":"HTTP "+str(ex.code)});continue
        except (ValueError,KeyError,IndexError,OSError) as ex:
            emit({"symbol":symbol,"error":type(ex).__name__});continue
        ok+=1
        if probe:
            n=sum(cross(c[:i]) for i in range(max(21,len(c)-19),len(c)+1))
            emit({"mode":"READ_ONLY","symbol":symbol,"last_closed_utc":datetime.datetime.fromtimestamp(bar/1000,datetime.timezone.utc).isoformat(),"crosses_last_20_closed_bars":n,"cross_now":cross(c),"spread_pct_now":round((ask-bid)/bid*100,4),"spread_pass_now":(ask-bid)/bid<=.002})
        else:
            decision=tick(s,symbol,c,bar,bid,ask,time.time())
            with db:db.execute("insert or replace into state values(1,?)",(json.dumps(s,allow_nan=False),))
            emit({"mode":"PAPER","symbol":symbol,"decision":decision,"buys":s["buys"],"sells":s["sells"],"net":round(s["net"],2),"fees_estimate":round(s["fees"],2),"position":s["symbol"]})
            if "PAPER_BUY" in decision or "PAPER_SELL" in decision:break
    if not ok:raise OSError("no fresh market data")
def run():
    directory=os.environ.get("BIL_STATE","./state");os.makedirs(directory,mode=0o700,exist_ok=True)
    lock=open(os.path.join(directory,"worker.lock"),"a")
    fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
    db=sqlite3.connect(os.path.join(directory,"bil.sqlite3"))
    db.execute("create table if not exists state (id integer primary key check(id=1), body text not null)")
    row=db.execute("select body from state where id=1").fetchone()
    s=json.loads(row[0]) if row else fresh()
    pairs={};refresh=0;errors=0
    while True:
        try:
            if time.monotonic()-refresh>600 or not pairs:pairs=catalog();refresh=time.monotonic()
            if s["symbol"] and s["symbol"] not in pairs:raise ValueError("held market unavailable")
            scan(pairs,s,db);errors=0;time.sleep(15)
        except (ValueError,KeyError,IndexError,OSError) as ex:
            errors+=1;emit({"mode":"PAPER","status":"PAUSED","error":type(ex).__name__});time.sleep(min(300,15*2**min(errors,5)))
class Test(unittest.TestCase):
    def setUp(self):self.s=fresh();self.c=[100.]*20+[110.]
    def trade(self,bid,ask,now=1,bar=60000):return tick(self.s,"BTC_TRY",self.c,bar,bid,ask,now)
    def test_roundtrip(self):
        self.assertIn("PAPER_BUY",self.trade(110,110));self.assertEqual(self.trade(110,110),"HOLD");self.assertIn("PAPER_SELL",self.trade(115,115,2));self.assertGreater(self.s["net"],0);self.assertGreater(self.s["fees"],0);self.assertEqual(self.trade(115,115,3),"ALREADY_PROCESSED")
    def test_stop(self):
        self.trade(110,110);self.assertIn("STOP",self.trade(100,100,2));self.assertLess(self.s["net"],0)
    def test_spread(self):self.assertEqual(self.trade(100,102),"SPREAD_TOO_WIDE")
    def test_timeout(self):self.trade(110,110);self.assertIn("TIME",self.trade(110,110,901))
    def test_no_signal(self):
        self.c=[100.]*21;self.assertEqual(self.trade(100,100),"NO_CROSS")
    def test_lock(self):self.s["locked"]=True;self.assertEqual(self.trade(110,110),"RISK_LOCK")
if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--probe",action="store_true");p.add_argument("--test",action="store_true");a=p.parse_args()
    if a.test:unittest.main(argv=["test"],verbosity=2)
    elif a.probe:scan(catalog(),fresh(),probe=True)
    else:run()
