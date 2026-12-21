# Android Studio App on Kotlin + Python server (Fast API) + QLite
## Start Python server
```
source ./venv/bin/activate
python -m uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```
Swagger Addres: http://127.0.0.1:8000/docs
