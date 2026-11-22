package ru.mirea.svinarenkomd.data.repository

import android.content.Context
import ru.mirea.svinarenkomd.data.ml.TFLiteClothingClassifier
import ru.mirea.svinarenkomd.domain.models.RecognitionResult
import ru.mirea.svinarenkomd.domain.repository.ClassifierRepository

class ClassifierRepositoryImpl(
    context: Context
) : ClassifierRepository {

    private val classifier = TFLiteClothingClassifier(context.applicationContext)

    override fun recognizeClothing(imagePath: String): RecognitionResult {
        return classifier.classify(imagePath)
    }
}
