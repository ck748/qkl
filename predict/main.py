import base64
import json
import cv2
import numpy as np
from flask import Flask, request
from ultralytics import YOLO  # 修改这里

app = Flask(__name__)
# Flask 3.1 起默认限制非文件表单字段为 500KB，相机图片的 base64 会超限报 413
app.config['MAX_FORM_MEMORY_SIZE'] = None
app.config['MAX_CONTENT_LENGTH'] = None

@app.route('/test', methods=['get'])
def test():
    return "200"

@app.route('/detect', methods=['post'])
def predict():
    try:
        img_base = request.form.get("imgurl")
        if not img_base:
            return json.dumps({"error": "图片数据为空"}, ensure_ascii=False), 400
        
        print(f"[调试] 收到图片Base64长度: {len(img_base)}")
        
        img_bt = base64.b64decode(img_base)
        image_np = np.frombuffer(img_bt, dtype=np.uint8)
        image_np2 = cv2.imdecode(image_np, cv2.IMREAD_COLOR)
        
        if image_np2 is None:
            return json.dumps({"error": "图片解码失败"}, ensure_ascii=False), 400
        
        print(f"[调试] 图片尺寸: {image_np2.shape}")
        
        image = cv2.cvtColor(image_np2, cv2.COLOR_RGB2BGR)

        predicts = model(image, conf=0.4)
        print(f"[调试] 检测结果: {len(predicts[0].boxes)} 个目标")

        x = predicts[0].plot()
        data = cv2.imencode('.jpg', x)[1]
        image_bytes = data.tobytes()
        image_base4 = base64.b64encode(image_bytes).decode('utf8')
        result_list = []
        for box in predicts[0].boxes:
            result_list.append({"cls": box.cls.item(), "conf": box.conf.item(), "xywh": box.xywh.cpu().numpy().tolist()})

        mes = {}
        defections = []
        cate = {0.0: "裂痕", 1.0: "裂痕", 2.0: "裂痕", 3.0: "划痕", 4.0: "划痕", 5.0: "划痕"}
        for i in range(len(result_list)):
            res = {}

            res["l"] = int(result_list[i].get("xywh")[0][2] * 1000) / 1000
            res["h"] = int(result_list[i].get("xywh")[0][3] * 1000) / 1000
            res["x"] = int(result_list[i].get("xywh")[0][0] * 1000) / 1000
            res["y"] = int(result_list[i].get("xywh")[0][1] * 1000) / 1000
            res["score"] = result_list[i].get("conf")
            res["category"] = cate[result_list[i].get("cls")]
            defections.append(res)
        mes['imgBase64'] = image_base4
        mes['defections'] = defections
        
        print(f"[调试] 返回结果: 发现 {len(defections)} 个缺陷")
        return json.dumps(mes, ensure_ascii=False)
    except Exception as e:
        import traceback
        error_msg = f"错误: {str(e)}\n{traceback.format_exc()}"
        print(f"[错误] {error_msg}")
        return json.dumps({"error": str(e)}, ensure_ascii=False), 500

if __name__ == '__main__':
    model = YOLO('v10best.pt')  # 修改这里
    app.run(port=8090, host='0.0.0.0')

    