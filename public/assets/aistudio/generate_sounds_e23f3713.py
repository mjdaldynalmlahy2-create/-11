#!/usr/bin/env python3
"""
مولّد الحزمة الصوتية لتطبيق «مصاريف العائلة» (هوية صوتية هادئة)
--------------------------------------------------------------
* كل الأصوات مُصنَّعة برمجياً من الصفر (لا عيّنات ولا حقوق ملكية).
* كل النغمات من مقام البيات على الدو (D): D · E½♭ · F · G · A · B♭ · C · D
  لذلك لا يحدث نشاز مهما تداخلت الأصوات (قاعدة التصميم الأولى).
* التشغيل:  python3 generate_sounds.py  [مجلد_الإخراج]
  يخرج ملفات WAV (44.1kHz/16bit/mono) وOGG (إن توفر ffmpeg).
* كل المعاملات (decay, wet, peak) في أعلى كل دالة صوت لتعدّلها بأذنك.
"""
import os, sys, subprocess, wave, json
import numpy as np
from scipy.signal import butter, sosfilt, lfilter

SR = 44100
TONIC = 293.66                      # D4
rng = np.random.default_rng(7)      # ثابت ليخرج الصوت نفسه دائماً

# ── السلّم: السنتات فوق الدو الرابع (البيات: E نصف بيمول = +150 سنت)
SC = {'D3':-1200,'F3':-900,'A3':-500,'D4':0,'Eh4':150,'F4':300,'G4':500,'A4':700,
      'Bb4':800,'C5':1000,'D5':1200,'Eh5':1350,'F5':1500,'G5':1700,'A5':1900,
      'D6':2400,'D2':-2400,'A2':-1700}
def hz(n): return TONIC * 2 ** (SC[n] / 1200)

def T(d): return np.arange(int(SR * d)) / SR

# ═════════ أدوات التوليف ═════════
def pluck(freq, dur=1.6, decay=2.6, bright=0.78, amp=1.0):
    """نقرة وترية دافئة (عود/قانون ناعم): توافقيات متناقصة ولا توافقية خفيفة"""
    t = T(dur); y = np.zeros_like(t)
    for k in range(1, 13):
        fk = freq * k * np.sqrt(1 + 0.00022 * k * k)
        if fk > 8500: break
        a = (1.0 / k ** 1.12) * (bright ** (k - 1))
        d = decay * (1 + 0.5 * (k - 1))
        y += a * np.exp(-d * t) * np.sin(2*np.pi*fk*t + rng.uniform(0, 6.28))
    n = int(0.005 * SR); y[:n] *= np.linspace(0, 1, n)
    nz = rng.standard_normal(int(0.014*SR)) * np.exp(-np.arange(int(0.014*SR))/(0.0035*SR))
    nz = sosfilt(butter(2, 3500, 'low', fs=SR, output='sos'), nz)
    y[:len(nz)] += 0.035 * nz
    return amp * y / np.max(np.abs(y))

def bell(freq, dur=1.8, decay=2.0, amp=1.0):
    """جرس زجاجي ناعم (جزيئات لا توافقية قليلة)"""
    t = T(dur); y = np.zeros_like(t)
    for r, a, d in [(1,1,1),(2.0,.30,1.3),(2.76,.20,1.9),(4.1,.07,2.8),(5.4,.04,3.6)]:
        fk = freq * r
        if fk > 9000: continue
        y += a * np.exp(-decay*d*t) * np.sin(2*np.pi*fk*t + rng.uniform(0, 6.28))
    n = int(0.007 * SR); y[:n] *= np.linspace(0, 1, n)
    return amp * y / np.max(np.abs(y))

def pad(freqs, dur=3.0, att=0.7, rel=1.0, amp=1.0, detune=4.0):
    """وسادة صوتية دافئة: أمواج جيبية متباعدة قليلاً + توافقي ثانٍ هادئ"""
    t = T(dur); y = np.zeros_like(t)
    for fr in freqs:
        for dc in (-detune, 0.0, detune):
            f = fr * 2 ** (dc / 1200)
            y += np.sin(2*np.pi*f*t + rng.uniform(0, 6.28))
            y += 0.22 * np.sin(2*np.pi*2*f*t + rng.uniform(0, 6.28))
    env = np.ones_like(t)
    na, nr = int(att*SR), int(rel*SR)
    env[:na] = 0.5 - 0.5*np.cos(np.linspace(0, np.pi, na))
    env[-nr:] = np.minimum(env[-nr:], 0.5 + 0.5*np.cos(np.linspace(0, np.pi, nr)))
    y *= env
    return amp * y / np.max(np.abs(y))

def bubble(f0=520, f1=1250, dur=0.32, amp=1.0):
    """قطرة ماء: نغمة ترتفع بسرعة ثم تخبو"""
    t = T(dur)
    glide = 0.07
    fr = np.where(t < glide, f0 * (f1/f0) ** (t/glide), f1)
    ph = 2*np.pi*np.cumsum(fr)/SR
    y = np.sin(ph) * np.exp(-11*t) + 0.25*np.sin(2*ph) * np.exp(-17*t)
    n = int(0.003*SR); y[:n] *= np.linspace(0, 1, n)
    return amp * y / np.max(np.abs(y))

def air(dur=0.5, f_start=600, f_end=3000, amp=1.0, peak_pos=0.5):
    """نسمة هواء ناعمة تصعد أو تهبط (ضجيج مُرشَّح بعدة نطاقات)"""
    n = int(dur*SR); t = np.arange(n)/SR
    noise = rng.standard_normal(n); y = np.zeros(n)
    centers = np.geomspace(min(f_start, f_end), max(f_start, f_end), 9)
    if f_start > f_end: centers = centers[::-1]
    for i, c in enumerate(centers):
        sos = butter(2, [c*0.7, min(c*1.45, SR*0.45)], 'band', fs=SR, output='sos')
        band = sosfilt(sos, noise)
        mu = dur * (i + 0.5) / len(centers)
        env = np.exp(-0.5 * ((t - mu) / (dur*0.16)) ** 2)
        y += band * env
    g = np.sin(np.pi * np.clip(t/dur, 0, 1)) ** 1.2
    y *= g
    return amp * y / np.max(np.abs(y))

def tick(freq=1900, dur=0.08, decay=75, amp=1.0, wood=2.4):
    """نقرة خشبية صغيرة"""
    t = T(dur)
    y = np.sin(2*np.pi*freq*t)*np.exp(-decay*t) + 0.45*np.sin(2*np.pi*freq*wood*t)*np.exp(-decay*1.8*t)
    nz = rng.standard_normal(len(t)) * np.exp(-t/0.0015)
    nz = sosfilt(butter(2, 4500, 'low', fs=SR, output='sos'), nz)
    y += 0.12 * nz
    n = int(0.0012*SR); y[:n] *= np.linspace(0, 1, n)
    return amp * y / np.max(np.abs(y))

def knock(freq=125, dur=0.35, amp=1.0):
    """طرقة منخفضة مكتومة (للتنبيه الخفيف دون إزعاج)"""
    t = T(dur)
    fr = freq * (1 + 0.5*np.exp(-30*t))
    ph = 2*np.pi*np.cumsum(fr)/SR
    y = np.sin(ph)*np.exp(-14*t) + 0.3*np.sin(2*ph)*np.exp(-22*t)
    n = int(0.004*SR); y[:n] *= np.linspace(0, 1, n)
    return amp * y / np.max(np.abs(y))

def reverse(x):
    y = x[::-1].copy(); n = int(0.01*SR); y[-n:] *= np.linspace(1, 0, n); return y

def mix(parts, extra=0.0):
    """parts: [(زمن_البداية_بالثواني, إشارة, مستوى)]"""
    end = max(int(s*SR) + len(x) for s, x, g in parts) + int(extra*SR)
    out = np.zeros(end)
    for s, x, g in parts:
        i = int(s*SR); out[i:i+len(x)] += g * x
    return out

def reverb(x, wet=0.22, room=1.0, tail=1.4, damp=3600):
    """صدى غرفة ناعم (شرودر) مع تخميد للترددات العالية"""
    x = np.concatenate([x, np.zeros(int(tail*SR))])
    combs = [(1557,.80),(1617,.79),(1491,.81),(1422,.78),(1277,.77),(1356,.76)]
    acc = np.zeros_like(x)
    for d, g in combs:
        d = int(d*room)
        acc += lfilter([1.0], [1.0]+[0.0]*(d-1)+[-g], x)
    acc /= len(combs)
    for d, g in ((225,.5),(556,.5),(441,.5)):
        d = int(d*room)
        acc = lfilter([-g]+[0.0]*(d-1)+[1.0], [1.0]+[0.0]*(d-1)+[-g], acc)
    acc = sosfilt(butter(2, damp, 'low', fs=SR, output='sos'), acc)
    acc *= np.max(np.abs(x)) / (np.max(np.abs(acc)) + 1e-9)
    return (1-wet)*x + wet*acc

def finish(x, peak=0.4, fade_out=0.05, lp=9000, hp=45, trim_db=-62):
    x = sosfilt(butter(2, hp, 'high', fs=SR, output='sos'), x)
    x = sosfilt(butter(2, lp, 'low',  fs=SR, output='sos'), x)
    m = np.max(np.abs(x)); x = x / m
    thr = 10 ** (trim_db/20)
    idx = np.where(np.abs(x) > thr)[0]
    x = x[:min(len(x), idx[-1] + int(0.03*SR))]
    nf = min(int(fade_out*SR), len(x)//2)
    x[-nf:] *= np.linspace(1, 0, nf) ** 1.5
    ni = int(0.003*SR); x[:ni] *= np.linspace(0, 1, ni)
    return (x * peak).astype(np.float64)

# ═════════ الأصوات ═════════
S = {}   # الاسم → (إشارة, ملاحظة)

# 1) الهوية الصوتية «نغمة العائلة»: عبارة بيات هابطة تُختم بجرس: D→F→E½♭→D ثم A
sig = mix([
    (0.00, pad([hz('D2'), hz('A2')], 3.4, att=1.0, rel=1.4), 0.55),
    (0.15, pluck(hz('D4'), 2.0, 2.2), 0.80),
    (0.62, pluck(hz('F4'), 1.8, 2.4), 0.78),
    (1.08, pluck(hz('Eh4'), 1.8, 2.4), 0.72),
    (1.58, pluck(hz('D4'), 2.2, 2.0), 0.90),
    (2.05, bell(hz('A5'), 1.8, 1.8), 0.34),
    (2.05, bell(hz('D5'), 1.8, 2.2), 0.30),
])
S['startup_signature'] = finish(reverb(sig, wet=.34, room=1.15, tail=1.6), peak=.55, fade_out=.25)

S['login_success']  = finish(reverb(mix([(0,pluck(hz('A4'),1.2,3.0),.9),(0.22,bell(hz('D5'),1.4,2.4),.75)]),wet=.22), peak=.45)
S['login_fail']     = finish(reverb(mix([(0,knock(130,.35),1),(0.19,knock(108,.4),.85)]),wet=.12,tail=.4), peak=.40)
S['biometric_ok']   = finish(reverb(mix([(0,bell(hz('A5'),.9,3.4),.8),(0.07,bell(hz('D6'),.8,4.0),.45)]),wet=.18,tail=.5), peak=.36)

# مصاريف
S['expense_added']  = finish(reverb(mix([(0,bubble(520,1250,.30),.85),(0.09,bell(hz('G5'),1.2,3.0),.5)]),wet=.20,tail=.7), peak=.42)
S['expense_edited'] = finish(reverb(pluck(hz('A4'),.9,4.2),wet=.15,tail=.4), peak=.36)
S['expense_deleted']= finish(reverb(mix([(0,air(.45,2600,500,1),.5),(0.05,pluck(hz('D3'),.8,5.0,bright=.5),.8)]),wet=.12,tail=.4), peak=.36)
S['undo_restore']   = finish(reverb(mix([(0,reverse(pluck(hz('A4'),.55,6.0)),.7),(0.52,tick(1500,.09),.5)]),wet=.12,tail=.3), peak=.34)

# المزامنة
S['sync_start']     = finish(air(.65,500,2400,1), peak=.22, fade_out=.15)
S['sync_done']      = finish(reverb(mix([(0,bell(hz('D5'),1.3,2.6),.75),(0.17,bell(hz('F5'),1.3,2.6),.7),(0.34,bell(hz('A5'),1.5,2.4),.65)]),wet=.24,tail=.8), peak=.40)
S['sync_error']     = finish(reverb(mix([(0,pluck(hz('A4'),.9,3.6),.8),(0.26,pluck(hz('F4'),1.1,3.2),.8)]),wet=.18,tail=.5), peak=.38)

# الميزانية
S['budget_warning'] = finish(reverb(mix([(0,bell(hz('Eh5'),1.4,2.4),.7),(0.34,bell(hz('D5'),1.6,2.2),.7)]),wet=.22,tail=.8), peak=.40)
S['budget_exceeded']= finish(reverb(mix([(0,pad([hz('D3'),hz('F3')],2.0,att=.5,rel=.9),.55),(0.05,pluck(hz('F4'),1.4,2.8),.7),(0.5,pluck(hz('D4'),1.8,2.4),.75)]),wet=.26,tail=1.0), peak=.46, fade_out=.2)

# واجهة
S['tap']            = finish(tick(1900,.07), peak=.20, fade_out=.02)
S['toggle_on']      = finish(mix([(0,tick(1500,.06),.7),(0.045,tick(2200,.07),.85)]), peak=.22, fade_out=.02)
S['toggle_off']     = finish(mix([(0,tick(2000,.06),.8),(0.045,tick(1350,.07),.7)]), peak=.22, fade_out=.02)
S['modal_open']     = finish(air(.28,700,2600,1), peak=.16, fade_out=.1)
S['modal_close']    = finish(air(.22,2400,600,1), peak=.14, fade_out=.1)
S['camera_shutter'] = finish(mix([(0,tick(1200,.05,decay=110),1),(0.032,tick(800,.07,decay=90),.8)]), peak=.30, fade_out=.02)

# إشعارات
S['notify_reminder']= finish(reverb(mix([(0,pluck(hz('D5'),1.4,3.0),.8),(0.30,pluck(hz('F5'),1.4,3.0),.75),(0.62,pluck(hz('Eh5'),1.8,2.6),.8)]),wet=.24,tail=1.0), peak=.48)
S['notify_note']    = finish(reverb(mix([(0,bubble(700,1500,.22),.8),(0.1,bell(hz('D5'),.8,4.0),.35)]),wet=.15,tail=.4), peak=.36)

# حذف الكل (العدّ التنازلي)
S['countdown_tick'] = finish(knock(150,.12), peak=.30, fade_out=.04)
S['countdown_final']= finish(reverb(mix([(0,knock(95,.6),1),(0.02,pad([hz('D3')],1.0,att=.05,rel=.6),.35)]),wet=.2,tail=.6), peak=.46)

# التقييم بالنجوم: كل نجمة نغمة أعلى من مقام البيات
for i, n in enumerate(['D5','F5','G5','A5','D6'], 1):
    S[f'star_{i}'] = finish(reverb(bell(hz(n),1.0,3.0),wet=.18,tail=.5), peak=.36)

# إنجازات
S['debt_settled']   = finish(reverb(mix([
    (0,pad([hz('D3'),hz('A3'),hz('D4')],2.4,att=.4,rel=1.0),.5),
    (0.05,pluck(hz('D4'),2.0,2.4),.8),(0.28,pluck(hz('A4'),2.0,2.4),.75),(0.52,bell(hz('D5'),2.2,2.0),.7)]),wet=.30,tail=1.2), peak=.5, fade_out=.25)
S['goal_celebrate'] = finish(reverb(mix([
    (0.00,bell(hz('D5'),1.8,2.2),.7),(0.16,bell(hz('F5'),1.8,2.2),.7),
    (0.32,bell(hz('A5'),1.8,2.2),.7),(0.48,bell(hz('D6'),2.4,1.9),.6),
    (0.00,pad([hz('D3'),hz('A3')],2.6,att=.5,rel=1.2),.4)]),wet=.30,tail=1.4), peak=.50, fade_out=.3)

# أجواء هادئة اختيارية (حلقة سلسة بالتصميم: كل التردّدات تكمل دورات صحيحة)
def ambient_loop(dur=16.0):
    n = int(dur*SR); t = np.arange(n)/SR; y = np.zeros(n)
    def snap(f): return round(f*dur)/dur            # دورة صحيحة داخل الحلقة
    for name, g, lfo_k in [('D3',1.0,1),('A3',.7,2),('D4',.5,3),('Eh4',.22,5),('F4',.16,4)]:
        f = snap(hz(name))
        for dc in (-5, 5):
            ff = snap(f * 2 ** (dc/1200))
            lfo = 0.65 + 0.35*np.sin(2*np.pi*(lfo_k/dur)*t + lfo_k)
            y += g * lfo * np.sin(2*np.pi*ff*t + lfo_k*1.7)
    # نرشّح ثلاث نسخ متتالية ونأخذ الوسطى فقط ليكون حدّ الحلقة سلساً بلا طقطقة
    y3 = sosfilt(butter(2, 1800, 'low', fs=SR, output='sos'), np.concatenate([y, y, y]))
    y = y3[n:2*n]
    return (0.16 * y / np.max(np.abs(y)))
AMBIENT = ambient_loop()

# ═════════ الإخراج ═════════
def write_wav(path, x):
    pcm = np.clip(x, -1, 1)
    with wave.open(path, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((pcm * 32767).astype('<i2').tobytes())

def main(out):
    os.makedirs(out, exist_ok=True)
    info = {}
    items = list(S.items()) + [('ambient_calm_loop', AMBIENT)]
    for name, x in items:
        wav = os.path.join(out, name + '.wav'); write_wav(wav, x)
        ogg = os.path.join(out, name + '.ogg')
        try:
            subprocess.run(['ffmpeg','-y','-loglevel','error','-i',wav,'-c:a','libvorbis','-q:a','4',ogg], check=True)
        except Exception:
            ogg = None
        pk = float(np.max(np.abs(x))); rms = float(np.sqrt(np.mean(x**2)))
        info[name] = dict(duration_s=round(len(x)/SR,2), peak_dbfs=round(20*np.log10(pk),1),
                          rms_dbfs=round(20*np.log10(rms+1e-12),1),
                          wav_kb=round(os.path.getsize(wav)/1024,1),
                          ogg_kb=round(os.path.getsize(ogg)/1024,1) if ogg else None)
    json.dump(info, open(os.path.join(out,'_report.json'),'w',encoding='utf-8'), ensure_ascii=False, indent=1)
    return info

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else 'sounds'
    for k, v in main(out).items():
        print(f"{k:22s} {v['duration_s']:5.2f}s  peak {v['peak_dbfs']:6.1f}  rms {v['rms_dbfs']:6.1f}  wav {v['wav_kb']:7.1f}KB  ogg {v['ogg_kb']}KB")
