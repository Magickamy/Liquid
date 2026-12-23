# Poster segmentation evaluation

This benchmark runs the pinned U²-NetP TFLite model against deterministic synthetic
poster compositions with exact foreground masks. Cases cover multiple people in dark
clothing, an animal, a motorcycle, a product with thin details, and an animal with
thin appendages.

It records raw saliency masks and per-threshold IoU/F1/precision/recall. The workflow
uploads source posters, ground-truth masks, raw predictions, and report.json.

## Run locally

    python -m pip install numpy==1.26.4 pillow tflite-runtime==2.14.0
    python tools/poster-evaluation/benchmark.py

## Limitation

Synthetic compositions are useful for deterministic regression and post-processing
calibration, but do not prove quality on real movie/series posters. Before changing
production defaults, add manually labelled real poster images (including the reported
The Flaming Heart example) and compare the same metrics. The benchmark downloads the
model once and verifies its pinned size and SHA-256 before inference.
