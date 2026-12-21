from sqlalchemy import Column, Integer, String, ForeignKey
from sqlalchemy.orm import relationship

from app.database import Base


class Hospital(Base):
    __tablename__ = "hospitals"

    id = Column(Integer, primary_key=True, index=True)
    client_key = Column(String, nullable=True)

    name = Column(String, nullable=False)
    address = Column(String, nullable=False)
    phone = Column(String, nullable=False)

    departments = relationship(
        "Department",
        back_populates="hospital",
        cascade="all, delete-orphan"
    )


class Department(Base):
    __tablename__ = "departments"

    id = Column(Integer, primary_key=True, index=True)
    client_key = Column(String, nullable=True)

    hospital_id = Column(
        Integer,
        ForeignKey("hospitals.id"),
        nullable=False
    )
    name = Column(String, nullable=False)

    hospital = relationship(
        "Hospital",
        back_populates="departments"
    )

    doctors = relationship(
        "Doctor",
        back_populates="department",
        cascade="all, delete-orphan"
    )


class Doctor(Base):
    __tablename__ = "doctors"

    id = Column(Integer, primary_key=True, index=True)
    client_key = Column(String, nullable=True)

    department_id = Column(
        Integer,
        ForeignKey("departments.id"),
        nullable=False
    )

    full_name = Column(String, nullable=False, default="")

    last_name = Column(String, nullable=False, default="")
    first_name = Column(String, nullable=False, default="")
    middle_name = Column(String, nullable=False, default="")

    birth_date = Column(
        String,
        nullable=False,
        default="Не указана"
    )

    gender = Column(
        String,
        nullable=False,
        default="Не указан"
    )

    specialization = Column(String, nullable=False)
    phone = Column(String, nullable=False)

    department = relationship(
        "Department",
        back_populates="doctors"
    )