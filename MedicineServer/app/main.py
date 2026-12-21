from fastapi import FastAPI, Depends, HTTPException, Response
from sqlalchemy.orm import Session
from sqlalchemy import inspect, text

from app.database import Base, engine, get_db
from app import models, schemas


Base.metadata.create_all(bind=engine)


# =========================
# МИГРАЦИЯ БАЗЫ ДАННЫХ
# =========================

def migrate_database():
    inspector = inspect(engine)

    migrations = {
        "hospitals": {
            "client_key": (
                "ALTER TABLE hospitals "
                "ADD COLUMN client_key VARCHAR"
            )
        },
        "departments": {
            "client_key": (
                "ALTER TABLE departments "
                "ADD COLUMN client_key VARCHAR"
            )
        },
        "doctors": {
            "client_key": (
                "ALTER TABLE doctors "
                "ADD COLUMN client_key VARCHAR"
            ),
            "last_name": (
                "ALTER TABLE doctors "
                "ADD COLUMN last_name VARCHAR NOT NULL DEFAULT ''"
            ),
            "first_name": (
                "ALTER TABLE doctors "
                "ADD COLUMN first_name VARCHAR NOT NULL DEFAULT ''"
            ),
            "middle_name": (
                "ALTER TABLE doctors "
                "ADD COLUMN middle_name VARCHAR NOT NULL DEFAULT ''"
            ),
            "birth_date": (
                "ALTER TABLE doctors "
                "ADD COLUMN birth_date VARCHAR NOT NULL DEFAULT 'Не указана'"
            ),
            "gender": (
                "ALTER TABLE doctors "
                "ADD COLUMN gender VARCHAR NOT NULL DEFAULT 'Не указан'"
            )
        }
    }

    with engine.begin() as connection:

        for table_name, table_migrations in migrations.items():

            columns = {
                column["name"]
                for column in inspector.get_columns(table_name)
            }

            for column_name, sql in table_migrations.items():

                if column_name not in columns:
                    connection.execute(text(sql))

        # Перенос старого ФИО в поле фамилии
        connection.execute(
            text("""
                UPDATE doctors
                SET last_name = full_name
                WHERE last_name = ''
            """)
        )

        # Заполняем client_key для существующих записей.
        # Каждой записи присваивается собственный случайный ключ.
        for table_name in (
            "hospitals",
            "departments",
            "doctors"
        ):
            connection.execute(
                text(f"""
                    UPDATE {table_name}
                    SET client_key = lower(hex(randomblob(16)))
                    WHERE client_key IS NULL OR client_key = ''
                """)
            )

        # Уникальные индексы не позволяют создать две записи
        # с одинаковым client_key.
        for table_name in (
            "hospitals",
            "departments",
            "doctors"
        ):
            connection.execute(
                text(f"""
                    CREATE UNIQUE INDEX IF NOT EXISTS
                    ix_{table_name}_client_key
                    ON {table_name} (client_key)
                """)
            )


migrate_database()


app = FastAPI(
    title="Medicine API",
    description="API для приложения медицинских учреждений",
    version="1.0.0"
)


@app.get("/")
def root():
    return {"message": "Medicine API is running"}


# =========================
# ВСПОМОГАТЕЛЬНАЯ ФУНКЦИЯ
# =========================

def find_by_client_key(db: Session, model, client_key: str | None):
    if not client_key:
        return None

    return db.query(model).filter(
        model.client_key == client_key
    ).first()


# =========================
# HOSPITALS
# =========================

@app.get(
    "/api/hospitals",
    response_model=list[schemas.HospitalResponse]
)
def get_hospitals(db: Session = Depends(get_db)):
    return db.query(models.Hospital).order_by(
        models.Hospital.id
    ).all()


@app.post(
    "/api/hospitals",
    response_model=schemas.HospitalResponse,
    status_code=201
)
def create_hospital(
    hospital: schemas.HospitalCreate,
    db: Session = Depends(get_db)
):
    # Если запись с таким ключом уже существует,
    # возвращаем её вместо создания дубликата.
    existing = find_by_client_key(
        db,
        models.Hospital,
        hospital.client_key
    )

    if existing is not None:
        return existing

    db_hospital = models.Hospital(**hospital.model_dump())

    db.add(db_hospital)
    db.commit()
    db.refresh(db_hospital)

    return db_hospital


@app.put(
    "/api/hospitals/{hospital_id}",
    response_model=schemas.HospitalResponse
)
def update_hospital(
    hospital_id: int,
    hospital: schemas.HospitalCreate,
    db: Session = Depends(get_db)
):
    db_hospital = db.query(models.Hospital).filter(
        models.Hospital.id == hospital_id
    ).first()

    if db_hospital is None:
        raise HTTPException(
            status_code=404,
            detail="Hospital not found"
        )

    for key, value in hospital.model_dump().items():
        if key == "client_key" and value is None:
            continue

        setattr(db_hospital, key, value)

    db.commit()
    db.refresh(db_hospital)

    return db_hospital


@app.delete("/api/hospitals/{hospital_id}", status_code=204)
def delete_hospital(
    hospital_id: int,
    db: Session = Depends(get_db)
):
    db_hospital = db.query(models.Hospital).filter(
        models.Hospital.id == hospital_id
    ).first()

    if db_hospital is None:
        raise HTTPException(
            status_code=404,
            detail="Hospital not found"
        )

    db.delete(db_hospital)
    db.commit()

    return Response(status_code=204)


# =========================
# DEPARTMENTS
# =========================

@app.get(
    "/api/departments",
    response_model=list[schemas.DepartmentResponse]
)
def get_departments(
    hospital_id: int | None = None,
    db: Session = Depends(get_db)
):
    query = db.query(models.Department)

    if hospital_id is not None:
        query = query.filter(
            models.Department.hospital_id == hospital_id
        )

    return query.order_by(models.Department.id).all()


@app.post(
    "/api/departments",
    response_model=schemas.DepartmentResponse,
    status_code=201
)
def create_department(
    department: schemas.DepartmentCreate,
    db: Session = Depends(get_db)
):
    existing = find_by_client_key(
        db,
        models.Department,
        department.client_key
    )

    if existing is not None:
        return existing

    hospital = db.query(models.Hospital).filter(
        models.Hospital.id == department.hospital_id
    ).first()

    if hospital is None:
        raise HTTPException(
            status_code=404,
            detail="Hospital not found"
        )

    db_department = models.Department(
        **department.model_dump()
    )

    db.add(db_department)
    db.commit()
    db.refresh(db_department)

    return db_department


@app.put(
    "/api/departments/{department_id}",
    response_model=schemas.DepartmentResponse
)
def update_department(
    department_id: int,
    department: schemas.DepartmentCreate,
    db: Session = Depends(get_db)
):
    db_department = db.query(models.Department).filter(
        models.Department.id == department_id
    ).first()

    if db_department is None:
        raise HTTPException(
            status_code=404,
            detail="Department not found"
        )

    hospital = db.query(models.Hospital).filter(
        models.Hospital.id == department.hospital_id
    ).first()

    if hospital is None:
        raise HTTPException(
            status_code=404,
            detail="Hospital not found"
        )

    for key, value in department.model_dump().items():
        if key == "client_key" and value is None:
            continue

        setattr(db_department, key, value)

    db.commit()
    db.refresh(db_department)

    return db_department


@app.delete("/api/departments/{department_id}", status_code=204)
def delete_department(
    department_id: int,
    db: Session = Depends(get_db)
):
    db_department = db.query(models.Department).filter(
        models.Department.id == department_id
    ).first()

    if db_department is None:
        raise HTTPException(
            status_code=404,
            detail="Department not found"
        )

    db.delete(db_department)
    db.commit()

    return Response(status_code=204)


# =========================
# DOCTORS
# =========================

@app.get(
    "/api/doctors",
    response_model=list[schemas.DoctorResponse]
)
def get_doctors(
    department_id: int | None = None,
    db: Session = Depends(get_db)
):
    query = db.query(models.Doctor)

    if department_id is not None:
        query = query.filter(
            models.Doctor.department_id == department_id
        )

    return query.order_by(models.Doctor.id).all()


@app.post(
    "/api/doctors",
    response_model=schemas.DoctorResponse,
    status_code=201
)
def create_doctor(
    doctor: schemas.DoctorCreate,
    db: Session = Depends(get_db)
):
    existing = find_by_client_key(
        db,
        models.Doctor,
        doctor.client_key
    )

    if existing is not None:
        return existing

    department = db.query(models.Department).filter(
        models.Department.id == doctor.department_id
    ).first()

    if department is None:
        raise HTTPException(
            status_code=404,
            detail="Department not found"
        )

    data = doctor.model_dump()

    if not data["full_name"].strip():
        data["full_name"] = " ".join(
            part for part in [
                data["last_name"],
                data["first_name"],
                data["middle_name"]
            ] if part.strip()
        )

    db_doctor = models.Doctor(**data)

    db.add(db_doctor)
    db.commit()
    db.refresh(db_doctor)

    return db_doctor


@app.put(
    "/api/doctors/{doctor_id}",
    response_model=schemas.DoctorResponse
)
def update_doctor(
    doctor_id: int,
    doctor: schemas.DoctorCreate,
    db: Session = Depends(get_db)
):
    db_doctor = db.query(models.Doctor).filter(
        models.Doctor.id == doctor_id
    ).first()

    if db_doctor is None:
        raise HTTPException(
            status_code=404,
            detail="Doctor not found"
        )

    department = db.query(models.Department).filter(
        models.Department.id == doctor.department_id
    ).first()

    if department is None:
        raise HTTPException(
            status_code=404,
            detail="Department not found"
        )

    data = doctor.model_dump()

    if not data["full_name"].strip():
        data["full_name"] = " ".join(
            part for part in [
                data["last_name"],
                data["first_name"],
                data["middle_name"]
            ] if part.strip()
        )

    for key, value in data.items():
        if key == "client_key" and value is None:
            continue

        setattr(db_doctor, key, value)

    db.commit()
    db.refresh(db_doctor)

    return db_doctor


@app.delete("/api/doctors/{doctor_id}", status_code=204)
def delete_doctor(
    doctor_id: int,
    db: Session = Depends(get_db)
):
    db_doctor = db.query(models.Doctor).filter(
        models.Doctor.id == doctor_id
    ).first()

    if db_doctor is None:
        raise HTTPException(
            status_code=404,
            detail="Doctor not found"
        )

    db.delete(db_doctor)
    db.commit()

    return Response(status_code=204)