package com.cookbookanything.app.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RecipeDao {
    @Query(
        """
        SELECT r.id, r.title, r.categoryId, r.updatedAt, r.servings, r.prepMinutes, r.cookMinutes, r.waitMinutes, r.rating, r.favorite, r.source, r.tags, r.pinned,
            (SELECT p.fileName FROM photos p
             WHERE p.recipeId = r.id AND p.stepId IS NULL
             ORDER BY p.position LIMIT 1) AS coverPhoto,
            (SELECT group_concat(COALESCE(i.pencil, i.text), char(10)) FROM ingredients i WHERE i.recipeId = r.id) AS ingredientLines,
            (SELECT group_concat(COALESCE(s.pencil, s.text), char(10)) FROM steps s WHERE s.recipeId = r.id) AS stepLines,
            (SELECT COUNT(*) FROM cooked c WHERE c.recipeId = r.id) AS timesCooked,
            (SELECT MAX(c.cookedAt) FROM cooked c WHERE c.recipeId = r.id) AS lastCookedAt
        FROM recipes r
        ORDER BY r.updatedAt DESC
        """,
    )
    abstract fun observeSummaries(): Flow<List<RecipeSummaryRow>>

    @Query("SELECT COUNT(*) FROM recipes")
    abstract fun observeCount(): Flow<Int>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    abstract fun observeRecipe(id: String): Flow<RecipeWithDetails?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    abstract suspend fun getRecipe(id: String): RecipeWithDetails?

    @Transaction
    @Query("SELECT * FROM recipes")
    abstract suspend fun getAllRecipes(): List<RecipeWithDetails>

    @Query("SELECT id FROM recipes")
    abstract suspend fun allRecipeIds(): List<String>

    @Query("SELECT fileName FROM photos UNION SELECT photo FROM cooked WHERE photo IS NOT NULL")
    abstract suspend fun allPhotoNames(): List<String>

    // Upsert, not REPLACE: replacing the row would cascade-delete its comments and calendar entries.
    @Upsert
    abstract suspend fun upsertRecipe(recipe: RecipeEntity)

    @Insert
    abstract suspend fun insertIngredients(ingredients: List<IngredientEntity>)

    @Insert
    abstract suspend fun insertSteps(steps: List<StepEntity>)

    @Insert
    abstract suspend fun insertPhotos(photos: List<PhotoEntity>)

    @Query("DELETE FROM ingredients WHERE recipeId = :recipeId")
    abstract suspend fun deleteIngredients(recipeId: String)

    @Query("DELETE FROM steps WHERE recipeId = :recipeId")
    abstract suspend fun deleteSteps(recipeId: String)

    @Query("DELETE FROM photos WHERE recipeId = :recipeId")
    abstract suspend fun deletePhotos(recipeId: String)

    @Transaction
    open suspend fun saveRecipe(
        recipe: RecipeEntity,
        ingredients: List<IngredientEntity>,
        steps: List<StepEntity>,
        photos: List<PhotoEntity>,
    ) {
        upsertRecipe(recipe)
        deleteIngredients(recipe.id)
        deleteSteps(recipe.id)
        deletePhotos(recipe.id)
        insertIngredients(ingredients)
        insertSteps(steps)
        insertPhotos(photos)
    }

    @Query("DELETE FROM recipes WHERE id = :id")
    abstract suspend fun deleteRecipe(id: String)

    @Query("UPDATE ingredients SET checked = :checked WHERE id = :id")
    abstract suspend fun setIngredientChecked(id: String, checked: Boolean)

    @Query("UPDATE steps SET done = :done WHERE id = :id")
    abstract suspend fun setStepDone(id: String, done: Boolean)

    @Query("UPDATE ingredients SET pencil = :pencil WHERE id = :id")
    abstract suspend fun setIngredientPencil(id: String, pencil: String?)

    @Query("UPDATE steps SET pencil = :pencil WHERE id = :id")
    abstract suspend fun setStepPencil(id: String, pencil: String?)

    @Query("UPDATE recipes SET favorite = :favorite WHERE id = :id")
    abstract suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE recipes SET pinned = :pinned WHERE id = :id")
    abstract suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE recipes SET makes = :makes WHERE id = :id")
    abstract suspend fun setMakes(id: String, makes: Int)

    @Query("UPDATE recipes SET rating = :rating WHERE id = :id")
    abstract suspend fun setRating(id: String, rating: Int?)

    @Query("UPDATE ingredients SET checked = 0 WHERE recipeId = :recipeId")
    abstract suspend fun uncheckIngredients(recipeId: String)

    @Query("UPDATE steps SET done = 0 WHERE recipeId = :recipeId")
    abstract suspend fun uncheckSteps(recipeId: String)

    @Transaction
    open suspend fun resetProgress(recipeId: String) {
        uncheckIngredients(recipeId)
        uncheckSteps(recipeId)
    }

    @Insert
    abstract suspend fun insertComment(comment: CommentEntity)

    @Insert
    abstract suspend fun insertComments(comments: List<CommentEntity>)

    @Insert
    abstract suspend fun insertCooked(cooked: List<CookedEntity>)

    /** Stores a recipe from a backup, which also carries its comments and cooking history. */
    @Transaction
    open suspend fun restoreRecipe(
        recipe: RecipeEntity,
        ingredients: List<IngredientEntity>,
        steps: List<StepEntity>,
        photos: List<PhotoEntity>,
        comments: List<CommentEntity>,
        cooked: List<CookedEntity>,
    ) {
        saveRecipe(recipe, ingredients, steps, photos)
        insertComments(comments)
        insertCooked(cooked)
    }

    @Query("DELETE FROM comments WHERE id = :id")
    abstract suspend fun deleteComment(id: String)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAll(): List<CategoryEntity>

    @Upsert
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ScheduleDao {
    @Query(
        """
        SELECT s.id, s.recipeId, r.title AS recipeTitle, s.scheduledAt, s.slot
        FROM schedules s JOIN recipes r ON r.id = s.recipeId
        ORDER BY s.scheduledAt
        """,
    )
    fun observeSchedule(): Flow<List<ScheduledRecipeRow>>

    // A recipe planned more than once is listed once, at its earliest date. Optional ingredients stay off the list.
    @Query(
        """
        SELECT i.id AS ingredientId, COALESCE(i.pencil, i.text) AS text, i.checked, r.id AS recipeId, r.title AS recipeTitle
        FROM ingredients i
        JOIN recipes r ON r.id = i.recipeId
        JOIN (
            SELECT recipeId, MIN(scheduledAt) AS firstAt FROM schedules
            WHERE scheduledAt >= :from AND scheduledAt < :to GROUP BY recipeId
        ) s ON s.recipeId = r.id
        WHERE i.optional = 0
        ORDER BY s.firstAt, r.id, i.position
        """,
    )
    fun observeShoppingList(from: Long, to: Long): Flow<List<ShoppingItemRow>>

    /** The next planned recipe at or after [from]; what the home-screen widget shows. */
    @Query(
        """
        SELECT s.id, s.recipeId, r.title AS recipeTitle, s.scheduledAt, s.slot
        FROM schedules s JOIN recipes r ON r.id = s.recipeId
        WHERE s.scheduledAt >= :from ORDER BY s.scheduledAt LIMIT 1
        """,
    )
    suspend fun nextScheduled(from: Long): ScheduledRecipeRow?

    /** Ingredients of the recipes planned from [from] up to (not including) [to]. */
    @Query(
        """
        SELECT i.id AS ingredientId, COALESCE(i.pencil, i.text) AS text, i.checked, r.id AS recipeId, r.title AS recipeTitle
        FROM ingredients i JOIN recipes r ON r.id = i.recipeId
        WHERE r.id IN (SELECT recipeId FROM schedules WHERE scheduledAt >= :from AND scheduledAt < :to) AND i.optional = 0
        ORDER BY r.id, i.position
        """,
    )
    suspend fun shoppingItemsBetween(from: Long, to: Long): List<ShoppingItemRow>

    @Query("SELECT * FROM schedules")
    suspend fun getAll(): List<ScheduleEntity>

    @Query("SELECT id FROM schedules WHERE recipeId = :recipeId")
    suspend fun idsForRecipe(recipeId: String): List<String>

    @Insert
    suspend fun insert(schedule: ScheduleEntity)

    /** Returns -1 when a calendar entry with that id already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(schedule: ScheduleEntity): Long

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM day_notes")
    fun observeDayNotes(): Flow<List<DayNoteEntity>>

    @Query("SELECT * FROM day_notes")
    suspend fun getAllDayNotes(): List<DayNoteEntity>

    @Upsert
    suspend fun upsertDayNote(note: DayNoteEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingDayNotes(notes: List<DayNoteEntity>)

    @Query("DELETE FROM day_notes WHERE day = :day")
    suspend fun deleteDayNote(day: Long)
}
