#!/usr/bin/env python3
"""Compare untouched native Week dock captures (test dirs), masking ONLY the five symbols.
Usage: python qa/compare_nav_glyphs.py BASELINE OUTDIR [--contact output.png]
BASELINE: 1.2.4 DockGeometryTest PNG dir. OUTDIR: updated NavGlyphFamilyTest PNG dir.
Pillow is only needed for this optional cross-release raster comparison.
"""
import argparse, math
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFont

def ranges(cols,allowed_gap):
    spans=[]
    for x in cols:
        if spans and x<=spans[-1][1]+allowed_gap:spans[-1][1]=x
        else:spans.append([x,x])
    return spans

def analyse(a,b):
    assert a.size==b.size
    w,h=a.size;d=(w/432 if w>=600 else w/390);cy=round(51*d)  # DockGeometryTest ROI starts exactly 51dp above the dock centre; bottom may be screen-clipped.
    def mark(im):
        return [x for x in range(w) if any(min(im.getpixel((x,y))[:3])>146 for y in range(math.floor(cy-13*d),math.ceil(cy+13*d)))]
    cols=ranges(sorted(set(mark(a)+mark(b))),6*d)
    assert len(cols)==5, ('expected five distinct actual glyphs',cols)
    glyphs=[(x+y)*.5 for x,y in cols]
    changes=[0]*5;old_weight=[0]*5;new_weight=[0]*5;other=0;worst=0;count=0
    for y in range(max(0,math.floor(cy-26*d)),min(h,math.ceil(cy+26*d))):
      for x in range(w):
        p=a.getpixel((x,y))[:3];q=b.getpixel((x,y))[:3];diff=max(abs(s-t) for s,t in zip(p,q));m=next((k for k,c in enumerate(glyphs) if abs(x-c)<=13.75*d and abs(y-cy)<=13.75*d),-1)
        if m>=0:
            changes[m]+=int(diff>12)
            old_weight[m]+=int(min(p)>146);new_weight[m]+=int(min(q)>146)
        else:
            count+=1;worst=max(worst,diff);other+=int(diff>2)
    assert min(changes)>3*d*d,('one of five new icons looks unchanged',changes)
    assert other==0,('not just the five glyphs: dock, lens, gap, scene or separate Add changed',count,other,worst)
    return (count,other,worst,changes,old_weight,new_weight)
if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('baseline',type=Path);ap.add_argument('new',type=Path);ap.add_argument('--contact',type=Path);args=ap.parse_args()
    pair=None
    for api in (32,35):
        for w in (390,1080):
            k=f'api{api}-{w}';a=Image.open(args.baseline/k/'00-rest-week-actual.png').convert('RGB');b=Image.open(args.new/k/'native-tabs-1.png').convert('RGB')
            count,other,worst,chg,off,on=analyse(a,b);print(k,f'outside five artworks: {other}/{count} changed >2, max Δ={worst}. Actual changed pixels by glyph:',chg,'; before',off,'after',on)
            if api==35 and w==1080:pair=(a,b)
    if args.contact and pair:
        a,b=pair; deck=Image.new('RGB',(800,480),'#0d0d0d');draw=ImageDraw.Draw(deck)
        try:title=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',20)
        except OSError:title=ImageFont.load_default()
        for i,(label,img) in enumerate(zip(('1.2.4','1.2.5'),pair)):
            iw=760;ih=round(iw*img.height/img.width);yy=15+i*233;draw.text((29,yy),label,font=title,fill='#a5a5aa');deck.paste(img.resize((iw,ih),Image.Resampling.LANCZOS),(20,yy+39))
        deck.save(args.contact)
