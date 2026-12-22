$ErrorActionPreference = 'Stop'
python -m pip install --requirement requirements.txt
python -m PyInstaller --clean --noconfirm --onefile --name multimice --collect-all mediapipe main.py
