# Third-party model notices

## U²-NetP

Liquid uses the U²-NetP small salient-object segmentation model for local poster subject extraction.

- Project: https://github.com/xuebinqin/U-2-Net
- Model mirror: https://huggingface.co/wasi-master/u2netp-tflite
- Model file: `u2netp.tflite`
- SHA-256: `558136589a47e97f53944ac3f65ba56f4efb5f6bae8e92b573e7c463d20fdb58`
- Model size: 4,575,464 bytes
- License: Apache License 2.0
- Paper: Xuebin Qin et al., “U²-Net: Going Deeper with Nested U-Structure for Salient Object Detection”, Pattern Recognition, 2020.

The model is downloaded on first use, verified against the pinned SHA-256, and stored in app-private storage. Inference is performed on-device. No poster image is uploaded for segmentation.
