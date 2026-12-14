package com.cookbookanything.app.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation

// Ids are UUID strings so rows can be synced to the user's account later without renumbering.

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
)

@Entity(
    tableName = "recipes",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("categoryId")],
)
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val categoryId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val servings: Int? = null,
    val prepMinutes: Int? = null,
    val cookMinutes: Int? = null,
    // Version 4. The default values let the auto-migration add the columns to existing rows.
    val waitMinutes: Int? = null,
    val description: String? = null,
    val notes: String? = null,
    val source: String? = null,
    val rating: Int? = null,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    // Version 5. Tags are one per line.
    val tags: String? = null,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
    // Version 6.
    val video: String? = null,
    // Version 7.
    val makes: Int? = null,
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class IngredientEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val text: String,
    val checked: Boolean,
    val position: Int,
    @ColumnInfo(defaultValue = "0") val optional: Boolean = false,
    val pencil: String? = null,
)

@Entity(
    tableName = "steps",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class StepEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val text: String,
    val done: Boolean,
    val position: Int,
    val pencil: String? = null,
)

/** A photo of the recipe itself ([stepId] is null) or of one of its steps. */
@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class PhotoEntity(
    @PrimaryKey val fileName: String,
    val recipeId: String,
    val stepId: String?,
    val position: Int,
)

@Entity(
    tableName = "comments",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class CommentEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val text: String,
    val createdAt: Long,
)

@Entity(
    tableName = "schedules",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val scheduledAt: Long,
    /** A [com.cookbookanything.core.domain.model.MealSlot] name. Version 5. */
    val slot: String? = null,
)

/** The cook's note for one day of the calendar, by epoch day. Added in database version 5. */
@Entity(tableName = "day_notes")
data class DayNoteEntity(
    @PrimaryKey val day: Long,
    val note: String,
)

/** One finished run of cooking mode. Added in database version 3. */
@Entity(
    tableName = "cooked",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class CookedEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val cookedAt: Long,
    /** A photo of the result, taken after cooking. Version 5. */
    val photo: String? = null,
)

data class RecipeWithDetails(
    @Embedded val recipe: RecipeEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["recipeId"]) val ingredients: List<IngredientEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["recipeId"]) val steps: List<StepEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["recipeId"]) val photos: List<PhotoEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["recipeId"]) val comments: List<CommentEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["recipeId"]) val cooked: List<CookedEntity>,
) {
    val coverPhoto: String? get() = photos.filter { it.stepId == null }.minByOrNull { it.position }?.fileName
}

data class RecipeSummaryRow(
    val id: String,
    val title: String,
    val categoryId: String?,
    val coverPhoto: String?,
    /** All ingredient lines joined by line breaks; null when the recipe has none. */
    val ingredientLines: String?,
    /** All step texts joined by line breaks; null when the recipe has none. */
    val stepLines: String?,
    val servings: Int?,
    val prepMinutes: Int?,
    val cookMinutes: Int?,
    val waitMinutes: Int?,
    val rating: Int?,
    val favorite: Boolean,
    val source: String?,
    val timesCooked: Int,
    val lastCookedAt: Long?,
    val tags: String?,
    val pinned: Boolean,
    val updatedAt: Long,
)

data class ScheduledRecipeRow(
    val id: String,
    val recipeId: String,
    val recipeTitle: String,
    val scheduledAt: Long,
    val slot: String?,
)

data class ShoppingItemRow(
    val ingredientId: String,
    val text: String,
    val checked: Boolean,
    val recipeId: String,
    val recipeTitle: String,
)
