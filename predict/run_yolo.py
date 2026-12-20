import os

import main
from ultralytics import YOLO

main.model = YOLO("v10best.pt")
main.app.run(port=int(os.environ.get("PORT", "8091")), host="0.0.0.0")
