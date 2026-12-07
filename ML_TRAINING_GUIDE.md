# MobiSmish ML Training Pipeline Guide

This document describes how to train a machine learning model for phishing SMS detection and integrate it with the MobiSmish Android app.

## Dataset Requirements

### Recommended Datasets

1. **SMS Spam Collection** (UCI Repository)
   - ~5,500 messages
   - English only
   - Labels: spam/ham

2. **Phishing SMS Datasets**
   - Various Kaggle/GitHub datasets
   - Need to combine multiple sources

3. **Multilingual Datasets**
   - Tamil: Requires manual collection/annotation
   - Tanglish: Requires manual collection/annotation

### Data Format

CSV with columns:
```
message,label,language
"Your account will be blocked. Click here.",phishing,english
"Meeting at 3pm tomorrow.",legitimate,english
"உங்கள் வங்கி கணக்கு முடக்கப்படும்.",phishing,tamil
"Ungal bank account block aagum.",phishing,tanglish
```

## Training Pipeline (Python)

### 1. Environment Setup

```bash
python -m venv venv
source venv/bin/activate
pip install -r requirements.txt
```

### 2. Requirements

```
pandas>=2.0
scikit-learn>=1.3
numpy>=1.24
joblib>=1.3
sklearn-onnx>=1.15
onnxruntime>=1.16
tensorflow>=2.13
```

### 3. Training Script Structure

```python
# train_model.py
import pandas as pd
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.svm import LinearSVC
from sklearn.model_selection import train_test_split, cross_val_score
from sklearn.metrics import classification_report, confusion_matrix
from sklearn.pipeline import Pipeline
import joblib
import skl2onnx

# Load data
df = pd.read_csv('dataset.csv')
X = df['message'].values
y = df['label'].map({'legitimate': 0, 'phishing': 1}).values

# Train/test split
X_train, X_test, y_train, y_test = train_test_split(
    X, y, test_size=0.2, stratify=y, random_state=42
)

# TF-IDF Vectorizer with char and word n-grams
vectorizer = TfidfVectorizer(
    analyzer='char_wb',
    ngram_range=(2, 5),
    max_features=10000,
    lowercase=True,
    strip_accents='unicode'
)

# Logistic Regression classifier
clf = LogisticRegression(
    C=1.0,
    class_weight='balanced',
    max_iter=1000,
    random_state=42
)

# Pipeline
pipeline = Pipeline([
    ('tfidf', vectorizer),
    ('clf', clf)
])

# Train
pipeline.fit(X_train, y_train)

# Evaluate
y_pred = pipeline.predict(X_test)
print(classification_report(y_test, y_pred))
print(confusion_matrix(y_test, y_pred))

# Cross-validation
cv_scores = cross_val_score(pipeline, X, y, cv=5, scoring='f1')
print(f"CV F1: {cv_scores.mean():.4f} (+/- {cv_scores.std():.4f})")

# Export to ONNX
from skl2onnx import convert_sklearn
from skl2onnx.common.data_types import StringTensorType

initial_type = [('input', StringTensorType([None, 1]))]
onnx_model = convert_sklearn(pipeline, initial_types=initial_type)

with open('mobismish_model.onnx', 'wb') as f:
    f.write(onnx_model.SerializeToString())

# Also save joblib for reference
joblib.dump(pipeline, 'mobismish_model.pkl')
```

### 4. Character-Level Features (Better for Multilingual)

```python
# For Tamil/Tanglish, char n-grams work better
vectorizer = TfidfVectorizer(
    analyzer='char',
    ngram_range=(3, 6),
    max_features=15000,
    lowercase=True
)
```

### 5. Alternative: Linear SVM

```python
from sklearn.svm import LinearSVC
from sklearn.calibration import CalibratedClassifierCV

svm = LinearSVC(class_weight='balanced', max_iter=2000, random_state=42)
# Calibrate for probability outputs
clf = CalibratedClassifierCV(svm, cv=3)
```

## Android Integration

### 1. Add ONNX Runtime Dependency

In `app/build.gradle.kts`:
```kotlin
dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.17.0")
}
```

### 2. Model Inference Class

```kotlin
// detection/classifier/OnnxPhishingClassifier.kt
class OnnxPhishingClassifier(private val context: Context) {
    private var session: OrtSession? = null
    private val inputName = "input"
    private val outputName = "variable"

    fun initialize() {
        val assetManager = context.assets
        val modelPath = "mobismish_model.onnx"
        // Copy from assets to internal storage
        val file = File(context.filesDir, modelPath)
        if (!file.exists()) {
            assetManager.open(modelPath).use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        session = OrtSession.SessionOptions().apply {
            addConfigEntry("session.use_nnapi", "true")
        }.run { OrtEnvironment.getEnvironment().createSession(file.absolutePath, this) }
    }

    fun classify(text: String): Float {
        val inputTensor = OnnxTensor.createTensor(
            OrtEnvironment.getEnvironment(),
            arrayOf(text),
            arrayOf(1L, 1L)
        )
        val outputs = session!!.run(mapOf(inputName to inputTensor))
        val result = outputs[outputName]!!.value as Array<FloatArray>
        return result[0][1] // Probability of phishing class
    }
}
```

### 3. Convert to TensorFlow Lite (Alternative)

```python
# Convert to TFLite
import tensorflow as tf

# Save as SavedModel first
tf.saved_model.save(model, 'saved_model')
converter = tf.lite.TFLiteConverter.from_saved_model('saved_model')
converter.optimizations = [tf.lite.Optimize.DEFAULT]
tflite_model = converter.convert()

with open('mobismish_model.tflite', 'wb') as f:
    f.write(tflite_model)
```

### 4. TFLite Integration

```kotlin
// detection/classifier/TflitePhishingClassifier.kt
class TflitePhishingClassifier(private val context: Context) {
    private var interpreter: Interpreter? = null
    private val vectorizer: TfidfVectorizer // Load from assets

    fun initialize() {
        val modelFile = FileUtil.loadMappedFile(context, "mobismish_model.tflite")
        interpreter = Interpreter(modelFile)
    }

    fun classify(text: String): Float {
        val features = vectorizer.transform(text)
        val input = TensorBuffer.createFixedSize(intArrayOf(1, features.size), DataType.FLOAT32)
        input.loadArray(features.toFloatArray())
        val output = TensorBuffer.createFixedSize(intArrayOf(1, 2), DataType.FLOAT32)
        interpreter!!.run(input.buffer, output.buffer)
        return output.floatArray[1] // Phishing probability
    }
}
```

## Model Metadata

Create `model_metadata.json`:
```json
{
  "model_version": "1.0",
  "training_date": "2024-01-15",
  "dataset_size": 10000,
  "class_distribution": {"legitimate": 6000, "phishing": 4000},
  "language_distribution": {"english": 8000, "tamil": 1000, "tanglish": 1000},
  "features": "TF-IDF char n-grams (3-6)",
  "algorithm": "LogisticRegression",
  "metrics": {
    "accuracy": 0.96,
    "precision": 0.94,
    "recall": 0.95,
    "f1": 0.94
  },
  "threshold": 0.5,
  "input_format": "raw_text",
  "output_format": "probability_phishing"
}
```

## Evaluation Guidelines

### Key Metrics for Phishing Detection
- **Recall (Sensitivity)**: Critical - miss few phishing messages
- **Precision**: Important - minimize false alarms
- **F1-Score**: Balanced measure
- **False Positive Rate**: Should be < 2%

### Cross-Validation Strategy
- Stratified 5-fold CV
- Per-language evaluation
- Temporal splits (older → newer)

### Testing on Device
1. Build with model included
2. Test on 500+ real messages
3. Measure latency (< 50ms target)
4. Monitor battery impact

## Next Steps for Integration

1. [ ] Collect/annotate multilingual dataset
2. [ ] Train model with proper validation
3. [ ] Export to ONNX/TFLite
4. [ ] Add model to Android assets
5. [ ] Implement OnnxPhishingClassifier
6. [ ] Replace rule-based classifier
7. [ ] Add confidence calibration
8. [ ] A/B test with rule-based system

## Resources

- [ONNX Runtime Android](https://github.com/microsoft/onnxruntime/tree/main/docs/mobile/android)
- [TF Lite Android](https://www.tensorflow.org/lite/guide/android)
- [sklearn-onnx](https://github.com/onnx/sklearn-onnx)
- [Android ML Kit](https://developers.google.com/ml-kit)