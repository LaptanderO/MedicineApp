from pydantic import BaseModel, ConfigDict


class HospitalBase(BaseModel):
    client_key: str | None = None
    name: str
    address: str
    phone: str


class HospitalCreate(HospitalBase):
    pass


class HospitalResponse(HospitalBase):
    id: int
    model_config = ConfigDict(from_attributes=True)


class DepartmentBase(BaseModel):
    client_key: str | None = None
    hospital_id: int
    name: str


class DepartmentCreate(DepartmentBase):
    pass


class DepartmentResponse(DepartmentBase):
    id: int
    model_config = ConfigDict(from_attributes=True)


class DoctorBase(BaseModel):
    client_key: str | None = None

    department_id: int

    full_name: str = ""

    last_name: str = ""
    first_name: str = ""
    middle_name: str = ""

    birth_date: str = "Не указана"
    gender: str = "Не указан"

    specialization: str
    phone: str


class DoctorCreate(DoctorBase):
    pass


class DoctorResponse(DoctorBase):
    id: int
    model_config = ConfigDict(from_attributes=True)