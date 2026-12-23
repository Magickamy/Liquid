#!/usr/bin/env python3
"""Synthetic + real-world public-domain poster evaluation for U2NetP."""
from __future__ import annotations
import hashlib, json, os, urllib.request
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

MODEL_URL = "https://huggingface.co/wasi-master/u2netp-tflite/resolve/main/u2netp.tflite"
MODEL_SHA256 = "558136589a47e97f53944ac3f65ba56f4efb5f6bae8e92b573e7c463d20fdb58"
MODEL_BYTES = 4_575_464
ROOT = Path(__file__).resolve().parent
OUT = Path(os.environ.get("POSTER_EVAL_OUT", "poster-evaluation-results"))
REAL_POSTERS = [
    {"id":"the-general-1926","url":"https://upload.wikimedia.org/wikipedia/commons/0/0c/The_General_%281926%29_-_Movie_Poster_2.png","page":"https://commons.wikimedia.org/wiki/File:The_General_(1926)_-_Movie_Poster_2.png","license":"Public domain (US publication before 1931)"},
    {"id":"the-virginian-1929","url":"https://upload.wikimedia.org/wikipedia/commons/f/f0/Poster_-_Virginian%2C_The_%281929%29_01.jpg","page":"https://commons.wikimedia.org/wiki/File:Poster_-_Virginian,_The_(1929)_01.jpg","license":"Public domain (US publication before 1931)"},
    {"id":"imitation-of-life-1934","url":"https://upload.wikimedia.org/wikipedia/commons/5/5d/Imitation_of_Life_%281934_poster%29.jpg","page":"https://commons.wikimedia.org/wiki/File:Imitation_of_Life_(1934_poster).jpg","license":"Public domain (copyright not renewed, per Commons file page)"},
    {"id":"white-zombie-1932","url":"https://upload.wikimedia.org/wikipedia/commons/7/74/Poster_-_White_Zombie_01.jpg","page":"https://commons.wikimedia.org/wiki/File:Poster_-_White_Zombie_01.jpg","license":"Public domain in the US; other jurisdictions may differ"},
    {"id":"gullivers-travels-1939","url":"https://upload.wikimedia.org/wikipedia/commons/a/a6/Gullivers_travel_poster_2.jpg","page":"https://commons.wikimedia.org/wiki/File:Gullivers_travel_poster_2.jpg","license":"Public domain in the US; other jurisdictions may differ"},
]

def model_file():
    path = ROOT / "u2netp.tflite"
    if not path.exists() or path.stat().st_size != MODEL_BYTES:
        req = urllib.request.Request(MODEL_URL, headers={"User-Agent": "LiquidPosterEval/1.0"})
        with urllib.request.urlopen(req, timeout=60) as response:
            data = response.read()
        if len(data) != MODEL_BYTES or hashlib.sha256(data).hexdigest() != MODEL_SHA256:
            raise RuntimeError("Model failed size/SHA-256 verification")
        path.write_bytes(data)
    if hashlib.sha256(path.read_bytes()).hexdigest() != MODEL_SHA256:
        raise RuntimeError("Cached model SHA-256 mismatch")
    return path

def make_poster(kind, seed):
    rng = np.random.default_rng(seed)
    w, h = 640, 960
    y = np.linspace(0, 1, h, dtype=np.float32)[:, None]
    noise = rng.normal(0, 7, (h, w))
    base = np.stack([20 + 40*y + noise, 27 + 25*y + noise, 38 + 18*y + noise], axis=-1)
    image = Image.fromarray(np.uint8(np.clip(base, 0, 255)), "RGB")
    fg = ImageDraw.Draw(image)
    truth_img = Image.new("L", (w,h), 0); md = ImageDraw.Draw(truth_img)
    if kind == 0:
        for cx, top, scale, color in [(220,280,1.0,(25,38,65)), (390,330,.86,(38,42,48))]:
            r=int(42*scale)
            shape=[(cx-r,top+20),(cx+r,top+20),(cx+int(70*scale),top+int(310*scale)),(cx-int(70*scale),top+int(310*scale))]
            fg.ellipse((cx-r,top-r,cx+r,top+r), fill=color); fg.polygon(shape, fill=color)
            md.ellipse((cx-r,top-r,cx+r,top+r), fill=255); md.polygon(shape, fill=255)
    elif kind == 1:
        fg.ellipse((155,350,480,650), fill=(150,112,78)); fg.ellipse((355,285,500,440), fill=(150,112,78))
        fg.polygon([(385,310),(400,230),(440,310)], fill=(110,75,55))
        fg.polygon([(450,310),(490,245),(480,350)], fill=(110,75,55))
        md.ellipse((155,350,480,650), fill=255); md.ellipse((355,285,500,440), fill=255)
        md.polygon([(385,310),(400,230),(440,310)], fill=255); md.polygon([(450,310),(490,245),(480,350)], fill=255)
    elif kind == 2:
        fg.ellipse((130,650,290,810), outline=(8,8,10), width=28); fg.ellipse((385,650,545,810), outline=(8,8,10), width=28)
        poly=[(205,675),(270,510),(400,500),(480,670),(355,690)]
        fg.polygon(poly, fill=(170,28,35)); fg.polygon([(265,520),(320,420),(410,440),(445,520)], fill=(32,38,48))
        fg.line((320,430,270,365), fill=(190,195,205), width=18)
        md.ellipse((130,650,290,810), fill=255); md.ellipse((385,650,545,810), fill=255)
        md.polygon(poly, fill=255); md.polygon([(265,520),(320,420),(410,440),(445,520)], fill=255); md.line((320,430,270,365), fill=255, width=18)
    elif kind == 3:
        poly=[(270,300),(370,300),(350,410),(435,720),(390,800),(240,800),(195,720),(285,410)]
        fg.polygon(poly, fill=(180,155,115)); fg.line((320,300,320,190), fill=(190,200,210), width=10)
        fg.line((320,220,440,160), fill=(190,200,210), width=7)
        md.polygon(poly, fill=255); md.line((320,300,320,190), fill=255, width=10); md.line((320,220,440,160), fill=255, width=7)
    else:
        fg.ellipse((160,390,460,640), fill=(195,175,145)); fg.ellipse((385,320,520,465), fill=(195,175,145))
        fg.line((170,460,75,330), fill=(195,175,145), width=24)
        for x in (210,390):
            poly=[(x,590),(x+45,590),(x+30,820),(x-10,820)]
            fg.polygon(poly, fill=(145,120,95)); md.polygon(poly, fill=255)
        md.ellipse((160,390,460,640), fill=255); md.ellipse((385,320,520,465), fill=255); md.line((170,460,75,330), fill=255, width=24)
    ImageDraw.Draw(image, "RGBA").rectangle((0,40,w,135), fill=(0,0,0,75))
    ImageDraw.Draw(image, "RGBA").rectangle((0,850,w,960), fill=(0,0,0,110))
    return image, np.asarray(truth_img, dtype=np.uint8) > 0

def infer(interpreter, image):
    detail=interpreter.get_input_details()[0]; ih,iw=detail["shape"][1:3]
    rgb=np.asarray(image.resize((iw,ih), Image.Resampling.BILINEAR), dtype=np.float32)/255
    rgb/=max(float(rgb.max()),1/255)
    rgb=(rgb-np.array([.485,.456,.406],np.float32))/np.array([.229,.224,.225],np.float32)
    interpreter.set_tensor(detail["index"], rgb[None,...]); interpreter.invoke()
    outputs=interpreter.get_output_details()
    out=next((x for x in outputs if "1959" in x.get("name","")), outputs[-1])
    raw=interpreter.get_tensor(out["index"]).astype(np.float32).reshape(-1)
    if raw.size != iw*ih: raise RuntimeError(f"Unexpected output shape {out['shape']}")
    raw=(raw-raw.min())/max(float(raw.max()-raw.min()),1e-8)
    return np.asarray(Image.fromarray(raw.reshape(ih,iw), "F").resize(image.size, Image.Resampling.BILINEAR), dtype=np.float32)

def infer_letterbox(interpreter, image):
    detail = interpreter.get_input_details()[0]
    ih, iw = detail["shape"][1:3]
    fitted = image.copy(); fitted.thumbnail((iw, ih), Image.Resampling.BILINEAR)
    canvas = Image.new("RGB", (iw, ih), (0, 0, 0))
    left, top = (iw - fitted.width) // 2, (ih - fitted.height) // 2
    canvas.paste(fitted, (left, top))
    full = infer(interpreter, canvas)
    crop = full[top:top + fitted.height, left:left + fitted.width]
    return np.asarray(Image.fromarray(crop, "F").resize(image.size, Image.Resampling.BILINEAR), dtype=np.float32)

def infer_tiled(interpreter, image, tile_size=480, overlap=160):
    w, h = image.size; step = tile_size - overlap
    xs = list(range(0, max(w - tile_size, 0) + 1, step))
    ys = list(range(0, max(h - tile_size, 0) + 1, step))
    if not xs or xs[-1] != max(w - tile_size, 0): xs.append(max(w - tile_size, 0))
    if not ys or ys[-1] != max(h - tile_size, 0): ys.append(max(h - tile_size, 0))
    accum = np.zeros((h, w), dtype=np.float32); weights = np.zeros((h, w), dtype=np.float32)
    for y in ys:
        for x in xs:
            crop = image.crop((x, y, x + tile_size, y + tile_size))
            prediction = infer(interpreter, crop)
            accum[y:y + tile_size, x:x + tile_size] += prediction
            weights[y:y + tile_size, x:x + tile_size] += 1.0
    return accum / np.maximum(weights, 1.0)

def metric(pred, truth):
    p,t=pred.astype(bool),truth.astype(bool)
    tp=np.logical_and(p,t).sum(); fp=np.logical_and(p,~t).sum(); fn=np.logical_and(~p,t).sum()
    precision=tp/max(tp+fp,1); recall=tp/max(tp+fn,1)
    return {"iou":float(tp/max(tp+fp+fn,1)), "f1":float(2*precision*recall/max(precision+recall,1e-9)),
            "precision":float(precision), "recall":float(recall)}

def save_real_result(image, probability, stem, threshold=0.55):
    mask = np.uint8(np.clip(probability, 0, 1) * 255)
    Image.fromarray(mask).save(OUT / f"{stem}-soft-mask.png")
    alpha = np.uint8(probability >= threshold) * 255
    Image.fromarray(alpha).save(OUT / f"{stem}-binary-mask-{threshold:.2f}.png")
    rgba = image.convert("RGBA")
    rgba.putalpha(Image.fromarray(np.uint8(np.clip(probability, 0, 1) * 255)))
    rgba.save(OUT / f"{stem}-cutout.png")
    return float((alpha > 0).mean())

def run_real_posters(interpreter):
    results = []
    real_dir = OUT / "real-posters"; real_dir.mkdir(parents=True, exist_ok=True)
    for item in REAL_POSTERS:
        req = urllib.request.Request(item["url"], headers={"User-Agent":"LiquidPosterEval/1.0"})
        with urllib.request.urlopen(req, timeout=60) as response:
            data = response.read()
        image = Image.open(__import__("io").BytesIO(data)).convert("RGB")
        image.save(real_dir / f'{item["id"]}-source.jpg', quality=95)
        # Compare original resolution with the app's current Coil-sized input.
        app_image = image.copy()
        app_image.thumbnail((640, 960), Image.Resampling.LANCZOS)
        variants = {
            "fullres-stretch-global": (image, infer(interpreter, image)),
            "fullres-aspect-letterbox": (image, infer_letterbox(interpreter, image)),
            "fullres-overlap-tiles": (image, infer_tiled(interpreter, image)),
            "app-640x960-stretch-global": (image, np.asarray(Image.fromarray(infer(interpreter, app_image), "F").resize(image.size, Image.Resampling.BILINEAR), dtype=np.float32)),
        }
        row = {**item, "width":image.width, "height":image.height, "bytes":len(data), "variants":{}}
        for name, (canvas, probability) in variants.items():
            ratio = save_real_result(canvas, probability, f'{item["id"]}-{name}')
            row["variants"][name] = {"foreground_ratio_at_0_55":ratio}
        results.append(row)
        print(f'Real poster evaluated: {item["id"]} ({image.width}x{image.height})')
    (OUT/"real-poster-report.json").write_text(json.dumps(results,indent=2),encoding="utf-8")

def main():
    try: from tflite_runtime.interpreter import Interpreter
    except ImportError as exc: raise SystemExit("Install tflite-runtime==2.14.0") from exc
    OUT.mkdir(parents=True, exist_ok=True)
    interpreter=Interpreter(model_path=str(model_file()), num_threads=2); interpreter.allocate_tensors()
    cases=[make_poster(i,100+i) for i in range(5)]
    thresholds=(.20,.30,.35,.40,.45,.50,.55,.60,.70)
    methods=("stretch-global","aspect-preserving-letterbox","overlapping-480px-tiles")
    results={(m,t):[] for m in methods for t in thresholds}
    report={"model":"U2NetP","model_bytes":MODEL_BYTES,"comparison":"global vs aspect-preserving vs overlapping tiles","cases":[]}
    for i,(poster,truth) in enumerate(cases):
        poster.save(OUT/f"poster-{i}.png")
        Image.fromarray(truth.astype(np.uint8)*255).save(OUT/f"ground-truth-{i}.png")
        predictions={"stretch-global":infer(interpreter,poster),
                     "aspect-preserving-letterbox":infer_letterbox(interpreter,poster),
                     "overlapping-480px-tiles":infer_tiled(interpreter,poster)}
        row={"id":i,"type":["multi-person-dark-clothing","animal","motorcycle","product-with-thin-details","dog-with-thin-legs"][i]}
        for method,prob in predictions.items():
            Image.fromarray(np.uint8(np.clip(prob,0,1)*255)).save(OUT/f"raw-mask-{i}-{method}.png")
            row[method]={}
            for t in thresholds:
                score=metric(prob>=t,truth); results[(method,t)].append(score); row[method][f"threshold_{t:.2f}"]=score
        report["cases"].append(row)
    report["ranked_configurations"]=[]
    for (method,t),rows in results.items():
        report["ranked_configurations"].append({"method":method,"threshold":t,
            **{f"mean_{k}":float(np.mean([r[k] for r in rows])) for k in ("iou","f1","precision","recall")}})
    report["ranked_configurations"].sort(key=lambda x:(x["mean_f1"],x["mean_iou"]),reverse=True)
    (OUT/"report.json").write_text(json.dumps(report,indent=2),encoding="utf-8")
    print(json.dumps(report["ranked_configurations"][:12],indent=2))
    run_real_posters(interpreter)
    print(f"Artifacts: {OUT.resolve()}")

if __name__=="__main__": main()
