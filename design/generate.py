import math,json,sys,datetime,os
R=sys.argv[1]+'/project/'; os.makedirs(R,exist_ok=True)
Y='#FCEE0A';C='#00E5FF';RED='#FF3B52';W='#F4F4EC';G='#A9A9A2';K='#0A0A0C';LN='#3C3C42';TR='#26262B'
CARBON='''.carbon{background-color:#0B0B0D;background-image:linear-gradient(27deg,#101012 5px,transparent 5px),linear-gradient(207deg,#101012 5px,transparent 5px),linear-gradient(27deg,#1E1E21 5px,transparent 5px),linear-gradient(207deg,#1E1E21 5px,transparent 5px),linear-gradient(90deg,#161618 10px,transparent 10px),linear-gradient(#18181A 25%,#141416 25%,#141416 50%,transparent 50%,transparent 75%,#212124 75%,#212124);background-position:0 5px,10px 0,0 10px,10px 5px,0 0,0 0;background-size:20px 20px}'''
def page(title,body,script,props={},extra=''):
    p=dict(props);p['$preview']={'width':1280,'height':800}
    return f'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Chakra+Petch:wght@600;700&family=Rajdhani:wght@600;700&display=swap">
<style>
body{{margin:0}}
a{{color:{Y}}}a:hover{{color:{C}}}
a:focus-visible,button:focus-visible{{outline:3px solid currentColor;outline-offset:-8px}}
{CARBON}
{extra}</style>
</helmet>
{body}
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{json.dumps(p,ensure_ascii=False)}'>
{script}
</script>
</body>
</html>
'''
SANS="font-family: 'Rajdhani', 'Arial Narrow', sans-serif; font-weight: 600; "
NUM="font-family: 'Chakra Petch', 'Arial Narrow', sans-serif; font-weight: 700; font-variant-numeric: tabular-nums; "
ROOT=f"position: relative; width: 1280px; height: 800px; box-sizing: border-box; padding: 20px 24px; display: flex; flex-direction: column; gap: 14px; overflow: hidden; {SANS}color: {W}"
UNIT="font-family: 'Chakra Petch', 'Arial Narrow', sans-serif; font-weight: 600; "
def cut(n):return f'clip-path: polygon(0 0, calc(100% - {n}px) 0, 100% {n}px, 100% 100%, {n}px 100%, 0 calc(100% - {n}px)); '
# framed panel with cut corners: outer = line colour, inner = face
def panel(inner,outer='',style='',n=20,line=LN,tag='section',attr=''):
    return f'<{tag} {attr} style="{cut(n)}background: {line}; padding: 2px; box-sizing: border-box; {outer}"><div style="{cut(n-1)}background: {K}; width: 100%; height: 100%; box-sizing: border-box; {style}">{inner}</div></{tag}>'
def nav(on):
    o=''
    for n,h in(('Daily','Main'),('Sport','Sport'),('Data','Data')):
        s=f'background: {Y}; color: #0B0B0D' if n==on else f'background: #1B1B1F; color: {W}'
        cur=' aria-current="page"' if n==on else ''
        o+=f'<a href="{h}.dc.html"{cur} style="{cut(16)}height: 68px; display: flex; align-items: center; justify-content: center; text-decoration: none; {NUM}font-size: 26px; {s}">{n}</a>\n'
    return f'<nav aria-label="Screens" style="flex: none; display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px">\n{o}</nav>'
def pt(r,f):
    a=math.radians(135+270*f);return 200+r*math.cos(a),200+r*math.sin(a)
def octa(r,cx=200,cy=200):
    return ' '.join(f'{cx+r*math.cos(math.radians(22.5+45*k)):.1f},{cy+r*math.sin(math.radians(22.5+45*k)):.1f}' for k in range(8))
RA=158
def gauge(size,label,unit,labels,key,seg,hot=None,vs=100):
    n=(len(labels)-1)*seg
    P=[pt(RA,i/n) for i in range(n+1)]
    line=lambda a,b:'M'+'L'.join(f'{x:.2f} {y:.2f}' for x,y in P[a:b+1])
    s=f'<svg aria-hidden="true" viewBox="0 0 400 400" width="{size}" height="{size}" style="display: block">'
    s+=f'<polygon points="{octa(198)}" fill="{K}" stroke="{LN}" stroke-width="2"></polygon>'
    # cyan corner brackets on four octagon vertices
    for k in(0,3,4,7):
        a=math.radians(22.5+45*k);x,y=200+198*math.cos(a),200+198*math.sin(a)
        e=1 if y<200 else -1
        h=[200+198*math.cos(math.radians(22.5+45*((k+(-1 if k in(0,4) else 1)*-1)%8))),200+198*math.sin(math.radians(22.5+45*((k+(-1 if k in(0,4) else 1)*-1)%8)))]
        dx,dy=(h[0]-x)*.16,(h[1]-y)*.16
        s+=f'<path d="M{x:.1f} {y+e*24:.1f}V{y:.1f}L{x+dx:.1f} {y+dy:.1f}" fill="none" stroke="{C}" stroke-width="3"></path>'
    s+=f'<path d="{line(0,n)}" fill="none" stroke="{TR}" stroke-width="28"></path>'
    if hot is not None:s+=f'<path d="{line(round(hot*n),n)}" fill="none" stroke="#6E1B28" stroke-width="28"></path>'
    s+=f'<path d="{line(0,n)}" fill="none" stroke="{{{{{key}Color}}}}" stroke-opacity="0.17" stroke-width="48" stroke-dasharray="{{{{{key}Dash}}}}"></path>'
    s+=f'<path d="{line(0,n)}" fill="none" stroke="{{{{{key}Color}}}}" stroke-width="28" stroke-dasharray="{{{{{key}Dash}}}}"></path>'
    g=''
    for i in range(n+1):
        a,b=pt(142,i/n),pt(174,i/n);g+=f'M{a[0]:.1f} {a[1]:.1f}L{b[0]:.1f} {b[1]:.1f}'
    s+=f'<path d="{g}" stroke="{K}" stroke-width="4"></path>'
    for i,t in enumerate(labels):
        x,y=pt(116,i/(len(labels)-1))
        s+=f'<text x="{x:.1f}" y="{y+7:.1f}" text-anchor="middle" font-family="Rajdhani, Arial Narrow, sans-serif" font-weight="700" font-size="21" fill="{W}">{t}</text>'
    s+=f'<g transform="{{{{{key}Needle}}}}"><path d="M382 200L342 191V209Z" fill="{W}"></path></g></svg>'
    k=size/400;LENS[key]=n*2*RA*math.sin(math.radians(270/n/2))
    return f'''<section style="position: relative; width: {size}px; height: {size}px; flex: none">
{s}
<div style="position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center">
<h2 style="margin: 0; font-size: {max(20,round(21*k))}px; line-height: 1.1; font-weight: 600; color: {G}">{label}</h2>
<div style="{NUM}font-size: {vs}px; line-height: 1">{{{{{key}Text}}}}</div>
<div style="{UNIT}font-size: {max(18,round(19*k))}px; line-height: 1.1; color: {G}">{unit}</div>
</div>
</section>'''
LENS={}
def helpjs():return f'''const LEN = {json.dumps({k:round(v,2) for k,v in LENS.items()})};
const dial = (key, value, min, max, color, text) => {{
  const f = Math.max(0, Math.min(1, (value - min) / (max - min)));
  return {{ [key + 'Dash']: (f * LEN[key]).toFixed(1) + ' 3000', [key + 'Needle']: 'rotate(' + (135 + 270 * f).toFixed(2) + ' 200 200)', [key + 'Color']: color, [key + 'Text']: text }};
}};
'''
# ---------- Daily
def tile(label,key,unit,lo,hi):
    return panel(f'''<h2 style="margin: 0; font-size: 26px; line-height: 1.1; font-weight: 600; color: {G}">{label}</h2>
<div style="{NUM}font-size: 104px; line-height: 1; white-space: nowrap; color: {{{{{key}Ink}}}}">{{{{{key}Text}}}}<span style="{UNIT}font-size: 28px; color: {G}"> {unit}</span></div>
<div><div style="position: relative; height: 34px; background: {TR}; overflow: hidden"><div style="position: absolute; left: 0; top: 0; bottom: 0; width: {{{{{key}Width}}}}; background: {{{{{key}Color}}}}"></div><div style="position: absolute; inset: 0; background: repeating-linear-gradient(110deg, transparent 0, transparent 12px, {K} 12px, {K} 16px)"></div></div>
<div style="margin-top: 6px; display: flex; justify-content: space-between; font-size: 20px; line-height: 1.1; color: {G}"><span>{lo}</span><span>{hi}</span></div></div>''','height: 302px','padding: 24px 26px; display: flex; flex-direction: column; justify-content: space-between')
oilg=gauge(540,'Engine oil','°C',['20','40','60','80','100','120','140','160'],'oil',4,110/140,136)
body=f'''<div class="carbon" style="{ROOT}">
<header style="flex: none; height: 44px; display: flex; align-items: center; justify-content: space-between; font-size: 24px">
<a href="Engine.dc.html" aria-label="Z4 E89, N54 engine. Change engine" style="{NUM}font-size: 28px; line-height: 44px; text-decoration: none; color: {Y}">Z4 E89 <span style="color: {W}">N54</span></a>
<div style="display: flex; gap: 32px; {UNIT}font-size: 20px; color: {G}"><span style="color: {C}">Dongle connected</span><span>Outside 7 °C</span><span style="color: {W}">18:42</span></div>
</header>
<main style="flex: 1; min-height: 0; display: grid; grid-template-columns: 326px 540px 326px; gap: 20px">
<div style="display: flex; flex-direction: column; justify-content: space-between">
{tile('Coolant','wt','°C','40','140')}
{tile('Intake air','iat','°C','−20','80')}
</div>
<div style="display: flex; flex-direction: column; gap: 14px">
{oilg}
<div style="{cut(18)}height: 64px; display: flex; align-items: center; justify-content: center; background: {{{{statusColor}}}}; color: #0B0B0D"><h1 style="margin: 0; {NUM}font-size: 32px; line-height: 1">{{{{status}}}}</h1></div>
</div>
<div style="display: flex; flex-direction: column; justify-content: space-between">
{tile('Battery','volt','V','10','16')}
{tile('Boost','bst','bar','−1','1.5')}
</div>
</main>
{nav('Daily')}
</div>'''
script=helpjs()+f'''const bar = (key, value, min, max, color, text) => ({{
  [key + 'Width']: (100 * Math.max(0, Math.min(1, (value - min) / (max - min)))).toFixed(1) + '%',
  [key + 'Color']: color, [key + 'Ink']: color === '{RED}' ? '{RED}' : '{W}', [key + 'Text']: text,
}});
// Temperature limits are placeholders until checked for the car.
class Component extends DCLogic {{
  renderVals() {{
    const oil = this.props.oil ?? 96, wt = this.props.coolant ?? 92, volt = this.props.battery ?? 14.2;
    const cold = oil < 60, warming = oil < 80, hot = oil >= 130;
    const oilColor = hot ? '{RED}' : cold ? '{C}' : '{Y}';
    return {{
      status: hot ? 'Oil too hot, ease off' : cold ? 'Cold engine, keep revs low' : warming ? 'Warming up' : 'Warm and ready',
      statusColor: oilColor,
      ...dial('oil', oil, 20, 160, oilColor, String(Math.round(oil))),
      ...bar('wt', wt, 40, 140, wt >= 120 ? '{RED}' : wt < 60 ? '{C}' : '{Y}', String(Math.round(wt))),
      ...bar('iat', 24, -20, 80, '{C}', '24'),
      ...bar('volt', volt, 10, 16, volt < 11.8 || volt > 15.2 ? '{RED}' : '{Y}', Number(volt).toFixed(1)),
      ...bar('bst', 0.1, -1, 1.5, '{C}', '0.1'),
    }};
  }}
}}'''
rng=lambda d,a,b,s,u:{"editor":"range","default":d,"min":a,"max":b,"step":s,"unit":u,"section":"Readings"}
open(R+'Main.dc.html','w').write(page('Daily gauges',body,script,{'oil':rng(96,20,160,1,'°C'),'coolant':rng(92,40,140,1,'°C'),'battery':rng(14.2,10,16,.1,'V')}))
# ---------- Sport
def peak(n,h,u):return f'<div style="display: flex; flex-direction: column; gap: 4px"><span style="font-size: 20px; line-height: 1; color: {G}">{n}</span><span style="{NUM}font-size: 34px; line-height: 1; white-space: nowrap">{{{{{h}}}}}<span style="{UNIT}font-size: 22px; color: {G}"> {u}</span></span></div>'
rev=panel(f'''<div style="flex: 1"><div style="position: relative; height: 60px; background: linear-gradient(90deg, {TR} 87.5%, #6E1B28 87.5%); overflow: hidden">
<div style="position: absolute; left: 0; top: 0; bottom: 0; width: {{{{rpmWidth}}}}; background: {{{{rpmColor}}}}"></div>
<div style="position: absolute; inset: 0; background: repeating-linear-gradient(110deg, transparent 0, transparent 15px, {K} 15px, {K} 20px)"></div></div>
<div style="margin-top: 4px; display: flex; justify-content: space-between; font-size: 20px; line-height: 1; color: {G}">{''.join(f'<span>{i}</span>' for i in range(9))}</div></div>
<div style="width: 150px; text-align: right"><div style="{NUM}font-size: 50px; line-height: 1; color: {{{{rpmInk}}}}">{{{{rpm}}}}</div><div style="font-size: 20px; line-height: 1.1; color: {G}">rpm</div></div>''','flex: none; height: 114px','padding: 10px 24px; display: flex; align-items: center; gap: 24px',attr='aria-label="Engine speed"')
boost=gauge(410,'Boost','bar',['−1','−0.5','0','0.5','1','1.5'],'boost',5,None,82)
gm=f'''<section aria-label="G-force" style="flex: none; width: 340px; height: 340px"><svg aria-hidden="true" viewBox="0 0 340 340" width="340" height="340" style="display: block"><polygon points="{octa(168,170,170)}" fill="{K}" stroke="{LN}" stroke-width="2"></polygon><circle cx="170" cy="170" r="120" fill="none" stroke="#45454B" stroke-width="2"></circle><circle cx="170" cy="170" r="60" fill="none" stroke="#45454B" stroke-width="2" stroke-dasharray="6 6"></circle><path d="M170 26V314M26 170H314" stroke="#45454B" stroke-width="2"></path><path d="{{{{gTrail}}}}" fill="none" stroke="{C}" stroke-width="5" stroke-linejoin="round"></path><g transform="{{{{gMove}}}}"><path d="M0 -26L26 0L0 26L-26 0Z" fill="{Y}" fill-opacity="0.2"></path><path d="M0 -16L16 0L0 16L-16 0Z" fill="{Y}"></path></g><g font-family="Rajdhani, Arial Narrow, sans-serif" font-size="20" font-weight="700" fill="{G}"><text x="178" y="104">0.5 g</text><text x="178" y="44">1.0 g</text></g></svg></section>'''
body=f'''<div class="carbon" style="{ROOT}">
<h1 style="position: absolute; width: 1px; height: 1px; margin: 0; overflow: hidden; clip-path: inset(50%)">Sport gauges</h1>
{rev}
<main style="flex: 1; min-height: 0; display: flex; align-items: center; justify-content: space-between; gap: 20px; padding: 0 8px">
{boost}
<section style="{cut(28)}width: 410px; height: 340px; box-sizing: border-box; padding: 22px 0; background: {K}; text-align: center; display: flex; flex-direction: column; align-items: center; justify-content: space-between"><div style="{NUM}font-size: 190px; line-height: 0.95">{{{{speed}}}}</div><div style="font-size: 26px; line-height: 1; color: {G}">km/h</div><div style="font-size: 26px; line-height: 1; color: {G}">0–100 <span style="{NUM}font-size: 44px; color: {{{{timerColor}}}}">{{{{timer}}}} s</span></div></section>
{gm}
</main>
{panel(peak('Peak boost','peakBoost','bar')+peak('Peak revs','peakRpm','rpm')+peak('Peak force','peakG','g')+peak('Engine oil','oil','°C')+peak('Intake air','intake','°C')+f'<button type="button" onClick="{{{{reset}}}}" style="{cut(12)}height: 60px; padding: 0 26px; border: 0; background: {C}; color: #0B0B0D; {NUM}font-size: 22px; cursor: pointer">Reset peaks</button>','flex: none; height: 88px','padding: 0 22px 0 28px; display: flex; align-items: center; justify-content: space-between; gap: 16px',attr='aria-label="Peak values"')}
{nav('Sport')}
</div>'''
script=helpjs()+f'''const GEARS = [0, 58, 98, 145];
// Simulated drive: 9 s full throttle, 5 s braking, 1.5 s standing still.
const drive = (t) => {{
  const pull = t < 9, stop = t >= 14;
  const v = pull ? 140 * (1 - Math.pow(1 - t / 9, 1.6)) : stop ? 0 : 140 * (1 - (t - 9) / 5);
  let g = 0; while (g < 2 && v >= GEARS[g + 1]) g++;
  const inGear = v / GEARS[g + 1];
  const rpm = stop ? 780 : Math.max(900, (pull ? 6900 : 5200) * inGear);
  const boost = pull ? Math.min(0.92, 0.1 + t * 0.7) - 0.05 * Math.sin(t * 3) : stop ? -0.65 : -0.72;
  return {{ v, rpm, boost, gx: stop ? 0 : 0.42 * Math.sin(t * 0.9), gy: pull ? 0.62 - 0.045 * t : stop ? 0 : -0.82 }};
}};
class Component extends DCLogic {{
  constructor(props) {{
    super(props);
    this.state = {{ t: 5.2, peaks: {{ boost: 0.94, rpm: 6900, g: 0.91 }} }};
    this.reset = () => this.setState((s) => {{
      const d = drive(s.t);
      return {{ peaks: {{ boost: d.boost, rpm: d.rpm, g: Math.hypot(d.gx, d.gy) }} }};
    }});
  }}
  componentDidMount() {{
    this.motion = window.matchMedia('(prefers-reduced-motion: reduce)');
    this.sync = () => {{
      clearInterval(this.timer);
      if (!this.motion.matches) this.timer = setInterval(() => this.step(), 80);
    }};
    this.motion.addEventListener('change', this.sync);
    this.sync();
  }}
  componentWillUnmount() {{
    clearInterval(this.timer);
    if (this.motion) this.motion.removeEventListener('change', this.sync);
  }}
  step() {{
    this.setState((s) => {{
      const t = (s.t + 0.08) % 15.5, d = drive(t), p = s.peaks;
      return {{ t, peaks: {{ boost: Math.max(p.boost, d.boost), rpm: Math.max(p.rpm, d.rpm), g: Math.max(p.g, Math.hypot(d.gx, d.gy)) }} }};
    }});
  }}
  renderVals() {{
    const {{ t, peaks }} = this.state, d = drive(t), red = d.rpm > 6600;
    const px = (q) => (170 + q.gx * 120).toFixed(1) + ' ' + (170 + q.gy * 120).toFixed(1);
    const trail = [];
    for (let i = 12; i >= 0; i--) trail.push(px(drive(Math.max(0, t - i * 0.08))));
    const minus = (n) => n.toFixed(2).replace('-', '−');
    return {{
      ...dial('boost', d.boost, -1, 1.5, '{Y}', minus(d.boost)),
      speed: String(Math.round(d.v)), rpm: String(Math.round(d.rpm / 10) * 10),
      rpmWidth: (d.rpm / 80).toFixed(1) + '%', rpmColor: red ? '{RED}' : '{Y}', rpmInk: red ? '{RED}' : '{W}',
      timer: Math.min(t, 4.9).toFixed(1), timerColor: t >= 4.9 ? '{Y}' : '{W}',
      gMove: 'translate(' + px(d) + ')', gTrail: 'M' + trail.join('L'),
      peakBoost: minus(peaks.boost), peakRpm: String(Math.round(peaks.rpm / 10) * 10), peakG: peaks.g.toFixed(2),
      oil: '104', intake: '31', reset: this.reset,
    }};
  }}
}}'''
open(R+'Sport.dc.html','w').write(page('Sport gauges',body,script))
# ---------- Data
rows=[('Engine oil','104 °C','21 °C','112 °C','BMW code'),('Coolant','92 °C','19 °C','97 °C','Standard OBD'),('Intake air','31 °C','9 °C','42 °C','Standard OBD'),('Boost','0.12 bar','−0.72 bar','0.94 bar','Calculated'),('Battery','14.2 V','12.3 V','14.6 V','Dongle'),('Engine load','38 %','12 %','100 %','Standard OBD'),('Throttle','22 %','0 %','100 %','Standard OBD'),('Ignition timing','9.0°','−2.5°','31.0°','Standard OBD'),('Timing per cylinder','8.5–9.0°','−3.0°','31.0°','Check on car'),('Low fuel pressure','5.1 bar','4.8 bar','5.4 bar','Check on car'),('High fuel pressure','118 bar','48 bar','152 bar','Check on car'),('Gearbox oil','84 °C','18 °C','89 °C','Check on car')]
wd=['30%','18%','16%','16%','20%'];hd=['Reading','Now','Lowest','Highest','Source']
al=lambda i:'right' if i in(1,2,3) else 'left'
pad=lambda i:'0 24px 0 56px' if i==4 else '0 24px'
t='<table class="t" style="width: 100%; table-layout: fixed"><thead><tr>'+''.join(f'<th scope="col" style="width: {wd[i]}; height: 44px; padding: {pad(i)}; box-sizing: border-box; text-align: {al(i)}; font-size: 22px; font-weight: 600; color: #0B0B0D; background: {Y}">{h}</th>' for i,h in enumerate(hd))+'</tr></thead><tbody>\n'
for r in rows:
    chk=r[4]=='Check on car';t+='<tr>'
    for i,v in enumerate(r):
        base=f'height: 46px; padding: {pad(i)}; box-sizing: border-box; text-align: {al(i)}; border-bottom: 1px solid #2A2A2F; white-space: nowrap; '
        if i==0:t+=f'<th scope="row" style="{base}font-size: 25px; font-weight: 600; color: {W}">{v}</th>'
        else:t+=f'<td style="{base}'+(f'{NUM}font-size: 25px; color: {W if chk else Y}' if i==1 else (f'font-size: 24px; color: {C if chk else G}' if i==4 else f'{UNIT}font-size: 22px; color: {G}'))+f'">{v}</td>'
    t+='</tr>\n'
t+='</tbody></table>'
body=f'''<div class="carbon" style="{ROOT}">
<header style="flex: none; height: 52px; display: flex; align-items: center; justify-content: space-between">
<h1 style="margin: 0; {NUM}font-size: 32px; color: {Y}">All readings</h1>
<a href="Alert.dc.html" style="{cut(12)}height: 52px; padding: 0 26px; display: flex; align-items: center; background: #1B1B1F; color: {W}; font-size: 24px; text-decoration: none">Test alert</a>
</header>
<main style="flex: 1; min-height: 0"><div style="{cut(20)}background: {K}">
{t}
</div></main>
{nav('Data')}
</div>'''
EMPTY='class Component extends DCLogic {\n  renderVals() { return {}; }\n}'
open(R+'Data.dc.html','w').write(page('All readings',body,EMPTY,extra='.t{border-collapse:separate;border-spacing:0;overflow:clip}.t tbody tr:last-child>*{border-bottom:0!important}\n'))
# ---------- Alert
GL='@keyframes glitch{from{transform:translate(-22px,5px)}25%{transform:translate(16px,-6px)}50%{transform:translate(-10px,3px)}75%{transform:translate(12px,0)}}.gl{animation:glitch .45s steps(1,end) 1}@media (prefers-reduced-motion:reduce){.gl{animation:none}}\n'
HZ=f'height: 84px; flex: none; background: repeating-linear-gradient(-45deg, #0B0B0D 0, #0B0B0D 40px, {Y} 40px, {Y} 80px)'
body=f'''<div role="alert" style="width: 1280px; height: 800px; box-sizing: border-box; display: flex; flex-direction: column; overflow: hidden; background: {Y}; color: #0B0B0D; {SANS}">
<div aria-hidden="true" style="{HZ}"></div>
<main style="flex: 1; min-height: 0; padding: 0 56px; display: flex; align-items: center; justify-content: space-between; gap: 40px">
<div style="position: relative; {NUM}font-size: 290px; line-height: 0.9; white-space: nowrap"><span class="gl" aria-hidden="true" style="position: absolute; left: 10px; top: 7px; color: {RED}">138°</span><span style="position: relative">138°</span></div>
<div style="width: 430px; flex: none; display: flex; flex-direction: column; gap: 22px">
<h1 style="margin: 0; {NUM}font-size: 88px; line-height: 0.95">Oil too hot</h1>
<p style="margin: 0; font-size: 34px; line-height: 1.2">Ease off and drive gently until it drops below 120 degrees.</p>
<a href="Main.dc.html" style="{cut(22)}margin-top: 8px; height: 104px; display: flex; align-items: center; justify-content: center; background: #0B0B0D; color: {Y}; {NUM}font-size: 40px; text-decoration: none">Got it</a>
</div>
</main>
<div aria-hidden="true" style="{HZ}"></div>
</div>'''
open(R+'Alert.dc.html','w').write(page('Oil temperature alert',body,EMPTY,extra=GL))
# ---------- Boot
BODY='M304 262A78 78 0 0 0 152 262L92 262C70 260 58 250 56 236C52 214 56 196 74 182C110 160 190 146 262 140C330 133 390 130 436 128C560 121 700 112 800 106C840 107 886 108 926 112C938 128 944 150 944 176C946 210 940 240 926 256L834 262A78 78 0 0 0 682 262Z'
ROOF='M588 50C620 37 680 33 716 43C760 57 804 88 842 106L798 109C774 90 740 66 704 59C670 53 630 54 598 62Z'
GLASS='M492 127C524 100 560 74 596 63C630 54 670 53 704 59C740 66 774 90 798 109Z'
DET='M322 194C430 176 700 162 936 150M330 238C470 240 590 230 672 198M506 128C497 170 500 220 512 248L674 248C702 220 702 160 688 116M322 196L354 189L347 207L327 211ZM262 140C340 152 430 146 476 126'
def wheel(x,cy=232):
    sp=''.join(f'M{12*math.cos(a+d):.1f} {12*math.sin(a+d):.1f}L{47*math.cos(a+d*.35):.1f} {47*math.sin(a+d*.35):.1f}' for a in[math.radians(-90+72*i) for i in range(5)] for d in(-.45,.45))
    return f'<g transform="translate({x} {cy})"><circle r="66" fill="#060607" stroke="#55555C" stroke-width="3"></circle><circle r="51" fill="#121215" stroke="{Y}" stroke-width="4"></circle><g transform="{{{{spin}}}}"><path d="{sp}" stroke="{W}" stroke-width="5" stroke-linecap="round" fill="none"></path></g><circle r="8" fill="{C}"></circle></g>'
streak=''.join(f'M{x} {y}h{l}' for x,y,l in[(-900,20,210),(-560,64,120),(-1100,96,260),(-300,-16,180),(-760,150,140),(-140,40,150),(-420,196,240),(-1250,30,160),(-60,120,110),(100,-6,170),(420,-28,200),(860,4,150),(960,84,190),(1000,170,120)])
car=f"""<svg role="img" aria-label="Z4 roadster, side view" viewBox="-116 -54 1232 380" width="1232" height="380" style="display: block; flex: none; margin: 0 -0px">
<defs><linearGradient id="bodyG" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3A3A42"></stop><stop offset="0.42" stop-color="#1A1A1E"></stop><stop offset="0.5" stop-color="#0C0C0E"></stop><stop offset="1" stop-color="#1B1B20"></stop></linearGradient><linearGradient id="beamG" x1="1" y1="0" x2="0" y2="0"><stop offset="0" stop-color="#EFFFFF" stop-opacity="0.85"></stop><stop offset="1" stop-color="{C}" stop-opacity="0"></stop></linearGradient><linearGradient id="sweepG" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="{Y}" stop-opacity="0"></stop><stop offset="0.5" stop-color="#FFFFFF" stop-opacity="0.75"></stop><stop offset="1" stop-color="{Y}" stop-opacity="0"></stop></linearGradient><clipPath id="bodyC"><path d="{BODY}"></path></clipPath></defs>
<g transform="{{{{streakMove}}}}" opacity="{{{{rush}}}}"><path d="{streak}" stroke="{C}" stroke-width="4" fill="none"></path><path d="{streak}" transform="translate(130 34)" stroke="{Y}" stroke-width="3" fill="none"></path></g>
<path d="M-116 299H1116" stroke="#55555C" stroke-width="3"></path><path d="M-2400 312H1200" transform="{{{{roadMove}}}}" stroke="{Y}" stroke-width="5" stroke-dasharray="70 50"></path>
<g transform="{{{{carMove}}}}">
<path d="M92 180L-240 128V306L92 196Z" fill="url(#beamG)" opacity="{{{{beam}}}}"></path>
<g opacity="{{{{fill}}}}">
<path d="M716 116C714 92 721 80 735 80C749 80 756 92 754 114ZM696 118C694 90 702 76 717 76C733 76 740 90 738 115Z" fill="#17171A" stroke="{C}" stroke-width="3"></path>
<path d="{GLASS}" fill="#0B2A30" fill-opacity="0.75" stroke="{C}" stroke-width="2" opacity="{{{{glass}}}}"></path>
<g transform="{{{{roofMove}}}}" opacity="{{{{roof}}}}"><path d="{ROOF}" fill="#222227" stroke="{Y}" stroke-width="4" stroke-linejoin="round"></path></g>
<path d="M476 128C510 100 550 68 588 50L598 60C564 76 530 100 502 127Z" fill="#17171A" stroke="{Y}" stroke-width="3" stroke-linejoin="round"></path>
<path d="{BODY}" fill="url(#bodyG)"></path>
<g clip-path="url(#bodyC)"><path d="M-260 300L-120 90H0L-140 300Z" transform="{{{{sweep}}}}" fill="url(#sweepG)"></path></g>
<path d="{DET}" fill="none" stroke="{C}" stroke-width="2.5" stroke-linejoin="round"></path>
<path d="M520 120L504 106C510 97 534 97 542 106L538 118Z" fill="#222227" stroke="{Y}" stroke-width="3"></path>
<path d="M57 208L72 200L72 226L57 232Z" fill="#0A0A0C" stroke="{C}" stroke-width="2.5"></path>
</g>
<path d="{BODY}" fill="none" stroke="{Y}" stroke-opacity="0.16" stroke-width="18" stroke-linejoin="round" stroke-dasharray="{{{{draw}}}}"></path>
<path d="{BODY}" fill="none" stroke="{Y}" stroke-width="5" stroke-linejoin="round" stroke-dasharray="{{{{draw}}}}"></path>
<g opacity="{{{{fill}}}}">{wheel(228)}{wheel(758)}</g>
<path d="M82 181C108 168 138 162 170 159L152 176C128 182 104 188 84 193Z" fill="{{{{lamp}}}}" stroke="{C}" stroke-width="2"></path>
<path d="M943 151L898 157C894 150 898 142 906 138L938 132Z" fill="{{{{tail}}}}" stroke="{RED}" stroke-width="2"></path>
</g></svg>"""
def step(n,k):
    return panel(f'<span style="font-size: 26px; line-height: 1.1; color: {G}">{n}</span><span style="{NUM}font-size: 32px; line-height: 1.1; color: {{{{{k}Color}}}}">{{{{{k}}}}}</span>','height: 108px','padding: 0 26px; display: flex; flex-direction: column; justify-content: center; gap: 6px',tag='div')
body=f"""<div class="carbon" style="{ROOT}; justify-content: space-between">
<h1 style="margin: 0; {NUM}font-size: 68px; line-height: 1.05; color: {{{{titleColor}}}}">{{{{title}}}}</h1>
{car}
<div role="status" style="display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px">
{step('Bluetooth dongle','dongle')}
{step('N54 engine computer','engine')}
{step('Sensors','sensors')}
</div>
<div style="display: grid; grid-template-columns: 300px minmax(0, 1fr); gap: 14px">
<button type="button" onClick="{{{{reconnect}}}}" style="{cut(20)}height: 84px; border: 0; background: #1B1B1F; color: {W}; {NUM}font-size: 28px; cursor: pointer">Reconnect</button>
<a href="Main.dc.html" style="{cut(20)}height: 84px; display: flex; align-items: center; justify-content: center; background: {Y}; color: #0B0B0D; {NUM}font-size: 34px; text-decoration: none">Open gauges</a>
</div>
</div>"""
script=f"""// Timeline in seconds: 0-2.6 outline draws while connecting, 3 connected,
// 3-3.5 lights flicker on, 3.3-6.5 wheels spin and the road rushes by, 5.6-7.4 the roof folds away.
const END = 8;
const clamp = (x) => Math.max(0, Math.min(1, x));
const ease = (x) => {{ const k = clamp(x); return k * k * (3 - 2 * k); }};
const span = (t, a, b) => ease((t - a) / (b - a));
class Component extends DCLogic {{
  constructor(props) {{
    super(props);
    this.state = {{ t: END }};
    this.reconnect = () => this.play();
  }}
  componentDidMount() {{ this.play(); }}
  componentWillUnmount() {{ cancelAnimationFrame(this.raf); }}
  play() {{
    cancelAnimationFrame(this.raf);
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {{ this.setState({{ t: END }}); return; }}
    const start = performance.now();
    const frame = (now) => {{
      const t = Math.min(END, Math.max(0, (now - start) / 1000));
      this.setState({{ t }});
      if (t < END) this.raf = requestAnimationFrame(frame);
    }};
    this.setState({{ t: 0 }});
    this.raf = requestAnimationFrame(frame);
  }}
  renderVals() {{
    const t = this.state.t, on = t >= 3;
    const flicker = !on ? 0 : t < 3.12 ? 1 : t < 3.22 ? 0.15 : t < 3.34 ? 1 : t < 3.42 ? 0.3 : 1;
    // Distance travelled: speeds up from 3.3 s, slows to a stop at 6.5 s.
    const u = clamp((t - 3.3) / 3.2), dist = 5200 * u * u * (3 - 2 * u);
    const rush = Math.sin(Math.PI * u), fold = span(t, 5.6, 7.4);
    const step = t < 1 ? 0 : t < 2 ? 1 : t < 3 ? 2 : 3;
    const out = {{
      title: on ? 'Z4 connected' : 'Connecting to your Z4', titleColor: on ? '{Y}' : '{W}',
      draw: (2700 * span(t, 0, 2.6)).toFixed(0) + ' 3000', fill: (0.12 + 0.88 * span(t, 2, 3)).toFixed(3),
      beam: (flicker * 0.8).toFixed(2), lamp: flicker > 0.5 ? '#F2FFFF' : '#0E3238', tail: flicker > 0.5 ? '{RED}' : '#4A1019',
      spin: 'rotate(' + (-(dist / 66) * 57.3 % 360).toFixed(1) + ')',
      roadMove: 'translate(' + (dist % 120).toFixed(1) + ' 0)',
      streakMove: 'translate(' + (dist * 0.42 % 1500 - 200).toFixed(1) + ' 0)', rush: rush.toFixed(2),
      carMove: 'translate(' + (-34 * rush).toFixed(1) + ' ' + (rush * 1.5 * Math.sin(t * 40)).toFixed(1) + ')',
      sweep: 'translate(' + (1300 * span(t, 3, 4.4)).toFixed(0) + ' 0)',
      roofMove: 'translate(822 107) rotate(' + (78 * fold).toFixed(1) + ') scale(' + (1 - 0.55 * fold).toFixed(3) + ') translate(-822 -107)',
      roof: (1 - span(t, 6.7, 7.4)).toFixed(2), glass: (1 - span(t, 5.6, 6.3)).toFixed(2),
      reconnect: this.reconnect,
    }};
    [['dongle', 'Connected'], ['engine', 'Connected'], ['sensors', '12 found']].forEach(([key, done], i) => {{
      out[key] = step > i ? done : step === i ? 'Connecting' : 'Waiting';
      out[key + 'Color'] = step > i ? '{Y}' : step === i ? '{C}' : '{G}';
    }});
    return out;
  }}
}}"""
open(R+'Boot.dc.html','w').write(page('Start-up',body,script))
# ---------- Engine choice
def spec(k,v,c,sep):return f'<div style="display: flex; justify-content: space-between; gap: 12px; padding: 9px 0; border-top: 1px solid {sep}; font-size: 24px; line-height: 1.15"><span style="color: {c}">{k}</span><span style="text-align: right">{v}</span></div>'
def eng(code,models,kind,gauges,on):
    bg,ink,sub,sep=(Y,'#0B0B0D','#3B3903','#A39A08') if on else('#151518','#C9C9C4',G,'#37373D')
    inner=f'<span style="display: block; {NUM}font-size: 104px; line-height: 0.95">{code}</span><span style="display: block; margin-top: 10px; {NUM}font-size: 28px; line-height: 1.2">{models}</span><span style="display: block; margin-top: 8px; font-size: 26px; line-height: 1.2; color: {sub}">{kind}</span>'
    act=f'<a href="Boot.dc.html" style="{cut(16)}height: 84px; display: flex; align-items: center; justify-content: center; background: #0B0B0D; color: {Y}; {NUM}font-size: 28px; text-decoration: none">Connect</a>' if on else f'<button type="button" disabled style="{cut(16)}height: 84px; border: 0; background: #26262B; color: {G}; {NUM}font-size: 26px">Coming later</button>'
    return f'<section style="{cut(28)}background: {bg}; color: {ink}; padding: 30px 28px 28px; display: flex; flex-direction: column; justify-content: space-between"><h2 style="margin: 0; font-weight: 600">{inner}</h2><div>{"".join(spec(k,v,sub,sep) for k,v in gauges)}</div>{act}</section>'
body=f"""<div class="carbon" style="{ROOT}; gap: 22px">
<header style="flex: none; display: flex; align-items: baseline; justify-content: space-between; gap: 24px"><h1 style="margin: 0; {NUM}font-size: 52px; line-height: 1.1; color: {W}">Choose your engine</h1><span style="font-size: 28px; color: {G}">BMW Z4 E89, 2009–2016</span></header>
<main style="flex: 1; min-height: 0; display: grid; grid-template-columns: 1.3fr 1fr 1fr; gap: 16px">
{eng('N54','sDrive35i, 35is','3.0 six, twin turbo',[('Main gauge','Oil temperature'),('Sport gauge','Boost'),('Extra','Fuel pressure')],True)}
{eng('N52','sDrive23i, 30i','2.5 and 3.0 six',[('Main','Oil temperature'),('Sport','G-force')],False)}
{eng('N20','sDrive18i, 20i, 28i','2.0 four, turbo',[('Main','Oil temperature'),('Sport','Boost')],False)}
</main>
</div>"""
open(R+'Engine.dc.html','w').write(page('Choose your engine',body,EMPTY))
# ---------- Phone, landscape 915 x 412
def phone(name,title,body,script,props={},extra=''):
    h=page(title,body,script,props,extra).replace('"width": 1280, "height": 800','"width": 915, "height": 412');open(R+name,'w').write(h)
PR=f"width: 915px; height: 412px; box-sizing: border-box; padding: 12px 12px 12px 40px; display: flex; gap: 12px; overflow: hidden; {SANS}color: {W}"
def pnav(on):
    o=''
    for n in('Daily','Sport','Data'):
        s=f'background: {Y}; color: #0B0B0D' if n==on else f'background: #1B1B1F; color: {W}'
        o+=f'<a href="Phone{n}.dc.html"{" aria-current=\"page\"" if n==on else ""} style="{cut(12)}display: flex; align-items: center; justify-content: center; text-decoration: none; {NUM}font-size: 22px; {s}">{n}</a>'
    return f'<nav aria-label="Screens" style="flex: none; width: 96px; display: grid; grid-template-rows: repeat(3, minmax(0, 1fr)); gap: 10px">{o}</nav>'
def mini(l,k,u):return panel(f'<span style="font-size: 20px; line-height: 1; color: {G}">{l}</span><span style="{NUM}font-size: 52px; line-height: 1; white-space: nowrap; color: {{{{{k}Ink}}}}">{{{{{k}Text}}}}<span style="{UNIT}font-size: 20px; color: {G}"> {u}</span></span><div style="height: 12px; background: {TR}"><div style="height: 12px; width: {{{{{k}Width}}}}; background: {{{{{k}Color}}}}"></div></div>','','padding: 14px 16px; display: flex; flex-direction: column; justify-content: space-between',n=14,tag='div')
main=open(R+'Main.dc.html').read();ms=main.split('data-props=')[1].split('>\n',1)[1].rsplit('\n</script>',1)[0]
mp={'oil':rng(96,20,160,1,'°C'),'coolant':rng(92,40,140,1,'°C'),'battery':rng(14.2,10,16,.1,'V')}
body=f"""<div class="carbon" style="{PR}">
{gauge(388,'Engine oil','°C',['20','40','60','80','100','120','140','160'],'oil',4,110/140,98)}
<main style="flex: 1; display: flex; flex-direction: column; gap: 10px">
<div style="{cut(12)}flex: none; height: 58px; display: flex; align-items: center; justify-content: center; background: {{{{statusColor}}}}; color: #0B0B0D"><h1 style="margin: 0; {NUM}font-size: 21px; line-height: 1">{{{{status}}}}</h1></div>
<div style="flex: 1; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); grid-template-rows: repeat(2, minmax(0, 1fr)); gap: 10px">{mini('Coolant','wt','°C')}{mini('Battery','volt','V')}{mini('Intake air','iat','°C')}{mini('Boost','bst','bar')}</div>
</main>
{pnav('Daily')}
</div>"""
phone('PhoneDaily.dc.html','Daily gauges, phone',body,ms,mp)
sp=open(R+'Sport.dc.html').read().split('data-props=')[1].split('>\n',1)[1].rsplit('\n</script>',1)[0]
body=f"""<div class="carbon" style="{PR}">
<main style="flex: 1; display: flex; flex-direction: column; gap: 10px">
<h1 style="position: absolute; width: 1px; height: 1px; margin: 0; overflow: hidden; clip-path: inset(50%)">Sport gauges</h1>
{panel(f'<div style="position: relative; height: 100%; background: linear-gradient(90deg, {TR} 87.5%, #6E1B28 87.5%); overflow: hidden"><div style="position: absolute; left: 0; top: 0; bottom: 0; width: {{{{rpmWidth}}}}; background: {{{{rpmColor}}}}"></div><div style="position: absolute; inset: 0; background: repeating-linear-gradient(110deg, transparent 0, transparent 13px, {K} 13px, {K} 17px)"></div></div>','flex: none; height: 66px','padding: 8px 14px',n=14,attr='aria-label="Engine speed"')}
<div style="flex: 1; min-height: 0; display: flex; align-items: center; gap: 12px">
{gauge(312,'Boost','bar',['−1','−0.5','0','0.5','1','1.5'],'boost',5,None,62)}
<section style="{cut(20)}flex: 1; height: 312px; box-sizing: border-box; padding: 16px 24px; background: {K}; display: flex; flex-direction: column; justify-content: space-between">
<div style="text-align: center"><div style="{NUM}font-size: 156px; line-height: 0.95">{{{{speed}}}}</div><div style="font-size: 24px; line-height: 1; color: {G}">km/h</div></div>
<div style="display: flex; justify-content: space-between; gap: 12px">{peak('0–100','timer','s')}{peak('Peak boost','peakBoost','bar')}{peak('Engine oil','oil','°C')}</div>
</section>
</div>
</main>
{pnav('Sport')}
</div>"""
phone('PhoneSport.dc.html','Sport gauges, phone',body,sp)
w2=['40%','20%','20%','20%']
t='<table class="t" style="width: 100%; table-layout: fixed"><thead><tr>'+''.join(f'<th scope="col" style="width: {w2[i]}; height: 42px; padding: 0 16px; box-sizing: border-box; text-align: {al(i)}; font-size: 20px; font-weight: 600; color: #0B0B0D; background: {Y}">{h}</th>' for i,h in enumerate(hd[:4]))+'</tr></thead><tbody>\n'
for r in rows:
    t+='<tr>'
    for i,v in enumerate(r[:4]):
        base=f'height: 48px; padding: 0 16px; box-sizing: border-box; text-align: {al(i)}; border-bottom: 1px solid #2A2A2F; white-space: nowrap; '
        t+=f'<th scope="row" style="{base}font-size: 22px; font-weight: 600; color: {W}">{v}</th>' if i==0 else f'<td style="{base}'+(f'{NUM}font-size: 21px; color: {W if r[4]=="Check on car" else Y}' if i==1 else f'{UNIT}font-size: 19px; color: {G}')+f'">{v}</td>'
    t+='</tr>\n'
t+='</tbody></table>'
body=f"""<div class="carbon" style="{PR}">
<main style="{cut(16)}flex: 1; height: 388px; overflow-y: auto; background: {K}"><h1 style="position: absolute; width: 1px; height: 1px; margin: 0; overflow: hidden; clip-path: inset(50%)">All readings</h1>
{t}
</main>
{pnav('Data')}
</div>"""
phone('PhoneData.dc.html','All readings, phone',body,EMPTY,extra='.t{border-collapse:separate;border-spacing:0;overflow:clip}.t tbody tr:last-child>*{border-bottom:0!important}\n')
def b(x,y,t):return{"x":x,"y":y,"w":1280,"h":800,"title":t,"is_interactive":True}
ph=lambda x,t:{**b(x,1960,t),"w":915,"h":412}
boards={"Main.dc.html":b(2720,0,"Daily"),"Engine.dc.html":b(0,0,"Choose engine"),"Boot.dc.html":b(1360,0,"Start-up"),"Sport.dc.html":b(0,920,"Sport"),"Data.dc.html":b(1360,920,"Data"),"Alert.dc.html":b(2720,920,"Alert"),"PhoneDaily.dc.html":ph(0,"Phone, Daily"),"PhoneSport.dc.html":ph(995,"Phone, Sport"),"PhoneData.dc.html":ph(1990,"Phone, Data")}
json.dump({"v":3,"createdOnFiles":{"v":1,"at":datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')},"title":"Z4 gauge display","launch":{"view":"canvas"},"pages":[],"boards":boards,"order":list(boards),"notes":{"sample":{"x":2985,"y":1960,"w":420,"text":"All readings are sample data and Sport plays a simulated drive. Temperature limits are placeholders until checked for the car.","fill":"orange"}},"designSystems":[]},open(R+'canvas.json','w'),indent=1)
