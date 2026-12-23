#!/usr/bin/env python3
"""Weeknotch 1.2: compile the shipped Android shader in Skia and read its actual pixels.

Host: pip install skia-python numpy (these are NOT app dependencies).
No substitute shader, expected-image rendering or normalized screenshot is used.
The CPU raster backend cannot certify a particular Android GPU/driver.
Optional --baseline <previous-LiquidLens.java> compares uniform-field moving highlights.
Optional --native-cache /path/to/qa-cache also runs the exact Java meshes and Android
12L software Canvas pixel regressions, offline, using the cache prepared by qa/android/run.sh.
Set WN_ANDROID_JAR / WN_BUILD_TOOLS to override the local Android SDK locations.
"""
import argparse
import json
import os
import re
import subprocess
import tempfile
from pathlib import Path

import numpy as np
import skia

ROOT=Path(__file__).resolve().parents[1]
W,H=224,104
SHAPE=(112.,52.,92.,22.)
# The navigation texture already contains the styled backdrop AND fresh foreground
# glyphs. Do not double-filter that foreground. Test standalone material separately.
DEFAULT=(1.,.22,1.,0.)
CLEAR=(1.,0.,1.,0.)
FULL=(1.,1.,1.,0.)
IDENTITY=(0.,0.,1.,0.)


def program(path):
    java=Path(path).read_text(encoding="utf-8")
    start=re.search(r"\bString\s+OPTICS\s*=",java)
    assert start,"Could not locate the production AGSL."
    last=re.search(r'^\s*"(?:[^"\\]|\\.)*"\s*;\s*$',java[start.end():],re.M)
    assert last,"Unterminated AGSL constant"
    body=java[start.end():start.end()+last.end()]
    shader="".join(json.loads(m.group(1)) for m in re.finditer(r'^\s*("(?:[^"\\]|\\.)*")',body,re.M))
    effect=skia.RuntimeEffect.MakeForShader(skia.String(shader))
    return effect,{u.name for u in effect.uniforms()}


def draw(prog,rgba,*,optics=DEFAULT,press=1.,direction=0.,light=False,tilt=(0.,0.),
         capture=(0.,0.,1.,1.),shape=SHAPE,dp=1.):
    effect,uniforms=prog
    builder=skia.RuntimeShaderBuilder(effect)
    bitmap=skia.Image.fromarray(rgba,colorType=skia.ColorType.kRGBA_8888_ColorType)
    source=bitmap.makeShader(skia.TileMode.kClamp,skia.TileMode.kClamp,skia.SamplingOptions(skia.FilterMode.kLinear))
    builder.setChild("under",source)
    builder.setUniform("shape",list(shape));builder.setUniform("capture",list(capture))
    builder.setUniform("material",[dp,press,direction,float(light)])
    if "tilt" in uniforms:builder.setUniform("tilt",list(tilt))
    if "optics" in uniforms:builder.setUniform("optics",list(optics))
    if "shoulder" in uniforms:builder.setUniform("shoulder",1.) # prior-release baseline
    if "dock" in uniforms:builder.setUniform("dock",1.)
    if "wobble" in uniforms:builder.setUniform("wobble",[0.,0.])
    surf=skia.Surface(W,H); c=surf.getCanvas();c.clear(skia.ColorTRANSPARENT)
    p=skia.Paint(AntiAlias=True);p.setShader(builder.makeShader())
    cx,cy,hw,hh=shape;c.drawRoundRect(skia.Rect.MakeLTRB(cx-hw,cy-hh,cx+hw,cy+hh),min(hw,hh),min(hw,hh),p)
    return surf.makeImageSnapshot().toarray(colorType=skia.ColorType.kRGBA_8888_ColorType)


def flat(col=18,alpha=255,w=W,h=H):
    out=np.empty((h,w,4),dtype=np.uint8);out[:,:,:3]=col;out[:,:,3]=alpha
    return out


def absolute_delta(a,b,mask):
    return int(np.max(np.abs(a[:,:,:3].astype(int)-b[:,:,:3].astype(int))[mask]))


def field_invariance(prog,assert_clean=True):
    worst_tilt=worst_prism=worst_lateral=0
    for level in (0,18,94,232,(27,86,190)):
        for light in (False,True):
            source=flat(level)
            for down in (0.,1.):
                left=draw(prog,source,press=down,direction=-.8,tilt=(-.95,-.55),light=light,optics=FULL)
                right=draw(prog,source,press=down,direction=.8,tilt=(.95,.55),light=light,optics=FULL)
                no_prism=draw(prog,source,press=down,direction=.8,tilt=(.95,.55),light=light,optics=CLEAR)
                mask=(left[:,:,3]>250)&(right[:,:,3]>250)
                worst_tilt=max(worst_tilt,absolute_delta(left,right,mask))
                worst_prism=max(worst_prism,absolute_delta(no_prism,right,mask))
                # Flat straight top of the stadium: a constant thin outline is OK.
                # A localized lamp or hotspot even at rest is not a flat-material rim.
                lateral=int(np.ptp(right[30:38,55:170,:3].astype(int),axis=1).max())
                worst_lateral=max(worst_lateral,lateral)
    if assert_clean:
        assert worst_tilt<=3,("Synthetic light follows a finger on a constant input",worst_tilt)
        assert worst_prism<=2,("Prism painted color where the background has no spatial detail",worst_prism)
        assert worst_lateral<=4,("Decorative localized hotspot on the flat straight lip",worst_lateral)
    return worst_tilt,worst_prism,worst_lateral


def profile_moments(rendered,background,col):
    # Subtract a rendering of the identical flat material. An additive tint,
    # painted rainbow or alpha border alone cannot pass this optical test.
    xs=np.arange(*col)
    sig=np.maximum(0.,rendered[52,xs,:3].astype(float)-background[52,xs,:3].astype(float))
    sig[rendered[52,xs,3]<252]=0.
    mass=sig.sum(axis=0)
    if mass.min()<180:return None
    return (xs[:,None]*sig).sum(axis=0)/mass


def stripe(prog,start,width,background,optics,right=True):
    source=flat();source[:,start:start+width,:3]=244
    return profile_moments(draw(prog,source,optics=optics),background,(112,204) if right else (20,112))


def pixel_optics(prog):
    vals=[CLEAR,DEFAULT,FULL]
    backgrounds=[draw(prog,flat(),optics=o) for o in vals]
    candidates=[]
    for srcx in range(176,197):
        side=[]
        for o,bg in zip(vals,backgrounds):
            r=stripe(prog,srcx,3,bg,o);l=stripe(prog,W-srcx-3,3,bg,o,False)
            if r is None or l is None:break
            side.append((r,l))
        if len(side)==3:candidates.append((srcx,side))
    assert candidates,"No actual edge texture was transmitted."
    zero=max(np.ptp(r,axis=0) for _,s in candidates for r in s[0])
    assert zero<.08,("Prism=0 has channel-dependent sampling",zero)
    # Choose the strongest two-sided response among ORIGINAL source positions,
    # then compare all settings at that SAME position. Mirroring direction
    # must reverse R/B displacement. An RGB tint or same skew everywhere fails.
    def displacement(pair):
        (r,l)=pair
        return float(r[2]-r[0]),float(l[2]-l[0])
    x,s=max(candidates,key=lambda row:min(abs(z) for z in displacement(row[1][2])))
    fullR,fullL=displacement(s[2]);defaultR,defaultL=displacement(s[1])
    assert fullR*fullL<0 and .12<min(abs(fullR),abs(fullL))<=max(abs(fullR),abs(fullL))<5.5,(x,fullR,fullL)
    assert defaultR*fullR>0 and defaultL*fullL>0 and .018<abs(defaultR)<abs(fullR)*.72,(defaultR,fullR)
    assert abs(abs(fullR)-abs(fullL))<.32,("independent cap geometry should mirror",fullR,fullL)
    r,l=s[0]
    assert np.mean(r)-x-1>4.,("No refraction of real source pixels at the side",x,r)
    base=draw(prog,flat(),optics=FULL)
    core=flat();core[:,106:112,:3]=244
    cen=profile_moments(draw(prog,core,optics=FULL),base,(90,134))
    assert cen is not None and np.ptp(cen)<.07,("Color fringing leaked into the central sheet",cen)
    # At zero prism, changing optical depth still changes the *shared* read position.
    identityBG=draw(prog,flat(),optics=IDENTITY)
    r0=stripe(prog,x,3,identityBG,IDENTITY)
    assert r0 is not None and abs(np.mean(r0)-x-1)<.12,(x,r0)
    return dict(source=x,green=float(r[1]),zero=float(zero),default=defaultR,full=fullR,mirror=fullL)


def luma(rgb):
    u=np.asarray(rgb,dtype=float)/255
    return float(np.array([.2126,.7152,.0722]) @ np.where(u<=.04045,u/12.92,((u+.055)/1.055)**2.4))


def readability_and_presets(prog):
    # Compare independently known startup/settings contract. A changed default is
    # intentional only if it updates both settings tests and its optical budget.
    java=(ROOT/"src/main/java/com/weeknotch/app/AppearancePrefs.java").read_text()
    presets={s:tuple(map(int,(a,b,c))) for s,a,b,c in re.findall(
        r"new\s+Config\(\s*Style\.(LIQUID|FROSTED|SOLID)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)",java)}
    assert presets=={"LIQUID":(84,62,22),"FROSTED":(64,40,12),"SOLID":(0,0,0)},presets
    # An already-composited icon texture: the actual shader should not wash out the glyph.
    texture=flat(18);texture[:,108:116,:3]=236
    ui=draw(prog,texture,optics=DEFAULT)
    ratio=(luma(ui[52,112,:3])+.05)/(luma(ui[52,145,:3])+.05)
    assert ratio>=8 and ui[0,0,3]==0 and ui[52,112,3]==255,("Insufficient sampled glyph/interior contrast",ratio)
    for light,n in ((False,18),(True,240)):
        im=draw(prog,flat(n),optics=DEFAULT,light=light)
        assert np.max(np.abs(im[52,112,:3].astype(int)-n))<=12,("Opaque wash on neutral glass",im[52,112])
    col=np.array([20,75,210]);rgb=draw(prog,flat(col),optics=DEFAULT)[52,112,:3]
    assert np.abs(rgb.astype(int)-col).max()<=15,("Opaque colored field shifted",rgb)
    blank=draw(prog,flat(0,alpha=0),light=True,optics=DEFAULT)
    assert blank[52,112,:3].min()>223,("Transparent backdrop not safely composited",blank[52,112])
    tiny=flat(16,w=120,h=64);tiny[:,37:44,1]=235
    mapped=draw(prog,tiny,capture=(32.,0.,.5,.5),optics=CLEAR)
    assert mapped[52,112,1]>205 and mapped[52,112,0]<46
    for sh in ((88,50,12,12),(90,50,17,10),(40,40,5,17),(25,25,.75,.75)):
        result=draw(prog,tiny,shape=sh,optics=FULL)
        assert result[:,:,3].max()>0 and result[0,0,3]==0,sh
    # Standalone material routing is also exercised, without touching nav compositing.
    high=flat(235);low=flat(16)
    def transferred(o):
        return float(np.abs(draw(prog,high,optics=o)[52,112,:3].astype(float)
                          - draw(prog,low,optics=o)[52,112,:3].astype(float)).mean())
    liquid=transferred((1.,.22,.84,0.));frost=transferred((40/62.,.12,.64,1.));solid=transferred((0.,0.,0.,0.))
    assert liquid>frost+8 and frost>solid+25 and solid<=3,(liquid,frost,solid)
    return ratio,liquid,frost,solid


def native_fallback(cache):
    cache=Path(cache).resolve();deps=cache/"deps";sdks=cache/"sdks"
    sdk=Path(os.environ.get("WN_ANDROID_JAR",ROOT/"toolchain/android-35/android.jar")).resolve()
    tools=Path(os.environ.get("WN_BUILD_TOOLS",ROOT/"toolchain/android-15")).resolve()
    jars=sorted(deps.glob("*.jar"))
    system35=sdks/"android-all-instrumented-15-robolectric-12650502-i7.jar"
    system32=sdks/"android-all-instrumented-12.1-robolectric-8229987-i7.jar"
    needed=(sdk,tools/"core-lambda-stubs.jar",deps/"robolectric-4.15.1.jar",system32,system35)
    missing=[str(x) for x in needed if not x.is_file()]
    if missing:
        raise SystemExit("Missing test-only dependencies; prepare the API 32/35 qa/android cache first: "+", ".join(missing))
    src=ROOT/"src/main/java/com/weeknotch/app"
    javac=["java","-m","jdk.compiler/com.sun.tools.javac.Main"]
    with tempfile.TemporaryDirectory(prefix="weeknotch-optics-") as work:
        out=Path(work);sep=os.pathsep;cp=lambda files:sep.join(str(f) for f in files)
        subprocess.run(javac+["-source","8","-target","8","-Xlint:-options","-encoding","UTF-8","-bootclasspath",
            cp([tools/"core-lambda-stubs.jar",sdk]),"-d",str(out)]+[str(src/(n+".java")) for n in
            ("AppearancePrefs","GlassDiffusion","DockMetrics","DockStadium","LiquidLens")]+[str(ROOT/"qa/LiquidMeshSmoke.java")],check=True)
        subprocess.run(["java","-cp",cp([out,sdk]),"com.weeknotch.app.LiquidMeshSmoke"],check=True)
        wrapper=out/"NativeLensTest.java"
        wrapper.write_text("""package com.weeknotch.app;
import org.junit.Test; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.annotation.*;
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=32,qualifiers="en-w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NativeLensTest {
 @Test public void actualSoftwarePixels(){LiquidMeshSmoke.nativeReadback(RuntimeEnvironment.getApplication());}
}
""",encoding="utf-8")
        subprocess.run(javac+["-classpath",cp([out,*jars,sdk]),"-d",str(out),str(wrapper)],check=True)
        subprocess.run(["java","-ea","-Xmx650m","-Djava.awt.headless=true",
            "-Drobolectric.dependency.dir="+str(sdks),"-Drobolectric.enabledSdks=32","-cp",cp([out,*jars,system35]),
            "org.junit.runner.JUnitCore","com.weeknotch.app.NativeLensTest"],check=True)


def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--baseline",type=Path)
    parser.add_argument("--native-cache",type=Path,help="Prepared offline Android 12L/35 Robolectric QA cache")
    opt=parser.parse_args()
    prod=program(ROOT/"src/main/java/com/weeknotch/app/LiquidLens.java")
    assert {"shape","capture","material","tilt","optics"}<=prod[1],("Missing 1.2 optics uniform",prod[1])
    dark=field_invariance(prod);result=pixel_optics(prod);contrast=readability_and_presets(prod)
    print("PASS actual Skia "+skia.__version__+" raster: constant-field worst ΔRGB: tilt=%d prism=%d lateral=%d."%dark)
    print("Source x={source} → G={green:.2f}px; zero chroma ≤{zero:.4f}px; measured R/B span default={default:.3f}px full={full:.3f}px, mirrored cap={mirror:.3f}px.".format(**result))
    print("Real sampled contrast %.2f:1; shader centre contrasts at liquid/frosted/zero-transmission settings %.1f/%.1f/%.1f levels."%contrast,flush=True)
    if opt.baseline:
        old=field_invariance(program(opt.baseline),assert_clean=False)
        print("Previous shader on the same flat fields: tilt=%d prism=%d lateral=%d."%old)
    if opt.native_cache:native_fallback(opt.native_cache)

if __name__=="__main__":main()

