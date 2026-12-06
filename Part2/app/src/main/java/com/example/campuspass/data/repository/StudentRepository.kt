package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Student
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Profile of the signed-in student. */
interface StudentRepository {
    fun currentStudent(): Flow<Student>
}

/** Demo student until Firebase Auth is connected. TODO: load from the users collection. */
class InMemoryStudentRepository(private val student: Student = SampleData.student) : StudentRepository {
    override fun currentStudent(): Flow<Student> = flowOf(student)
}
