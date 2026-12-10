package com.example.yum.ui.screens

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.example.yum.data.RecipeRepository
import com.example.yum.model.CreateRecipeParams
import com.example.yum.model.DraftRecipeIngredient
import com.example.yum.model.DraftRecipeStep
import com.example.yum.model.IngredientInsert
import com.example.yum.model.RecipeIngredient
import com.example.yum.model.RecipeInsert
import com.example.yum.model.RecipeStep
import com.example.yum.model.StepInsert
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateRecipeScreenViewModel @Inject constructor(
    private val repository: RecipeRepository
) : ViewModel() {
    private var recipeId: String? = null
    var isSaving by mutableStateOf(false)
        private set


    var title by mutableStateOf("")
    var description by mutableStateOf("")
    var visibility by mutableStateOf("")
    var yieldQuantity: String by mutableStateOf("")
    var yieldUnit by mutableStateOf("")
    var active by mutableStateOf(true)

    val ingredients = mutableStateListOf<DraftRecipeIngredient>()
    var editIngredient = mutableIntStateOf(-1)
    var ingredientInput by mutableStateOf(DraftRecipeIngredient())
    val steps = mutableStateListOf<DraftRecipeStep>()
    var editStep = mutableIntStateOf(-1)
    var stepInput by mutableStateOf(DraftRecipeStep())

    var showAddIngredient by mutableStateOf(false)
    var showNewStepField by mutableStateOf(false)
    var showAddIngredientSidepanel by mutableStateOf(true)

    fun init(recipeId: String?) {
        if (recipeId != null) {
            this.recipeId = recipeId
            loadRecipe(recipeId)
        }
    }

    fun resetEditStep() {
        editStep.intValue = -1
    }

    fun updateIngredientInput(input: DraftRecipeIngredient) {
        ingredientInput = input
    }

    fun saveIngredient() {
        if (ingredientInput.name.isBlank()) return

        val index = editIngredient.intValue
        if (index in ingredients.indices) {
            ingredients[index] = ingredientInput
        } else {
            ingredients.add(ingredientInput)
        }

        editIngredient.intValue = -1
        ingredientInput = DraftRecipeIngredient()
        closeAddIngredientPanel()
    }

    fun editIngredientAt(index: Int) {
        ingredientInput = ingredients[index]
        editIngredient.intValue = index
        showAddIngredient = true
    }

    fun toggleShowAddIngredient() {
        showAddIngredient = !showAddIngredient
    }

    fun openAddIngredientPanel() {
        editIngredient.intValue = -1
        ingredientInput = DraftRecipeIngredient()
        showAddIngredient = true
    }

    fun closeAddIngredientPanel() {
        showAddIngredient = false
    }

    fun cancelIngredientEdit() {
        editIngredient.intValue = -1
        ingredientInput = DraftRecipeIngredient()
        closeAddIngredientPanel()
    }

    fun toggleShowAddIngredientsSidepanel() {
        showAddIngredientSidepanel = !showAddIngredientSidepanel
    }

    fun openAddIngredientSidepanel() {
        showAddIngredientSidepanel = true
    }

    fun closeAddIngredientSidepanel() {
        showAddIngredientSidepanel = false
    }

    fun deleteIngredient(ingredient: DraftRecipeIngredient) {
        ingredients.remove(ingredient)
    }

    fun addStep() {
        if (stepInput.instruction.isBlank()) return

        steps.add(stepInput)
        stepInput = DraftRecipeStep()
    }

    fun updateStepInput(input: DraftRecipeStep) {
        stepInput = input
    }

    fun deleteStep(step: DraftRecipeStep) {
        steps.remove(step)
    }

    fun loadRecipe(id: String) {
        viewModelScope.launch {
            val recipe = repository.getRecipe(id)
            title = recipe.title
            description = recipe.description.toString()
            visibility = recipe.visibility
            ingredients.apply {
                clear()
                addAll(recipe.recipeIngredients.map { i ->
                    DraftRecipeIngredient(
                        i.name,
                        i.quantity?.toString() ?: "",
                        i.unit ?: "",
                        i.notes ?: "",
                        groupNumber = i.groupNumber
                    )
                })
            }
            steps.apply {
                clear()
                addAll(recipe.recipeSteps.map { s ->
                    DraftRecipeStep(
                        recipeId = s.recipeId,
                        sortOrder = s.sortOrder,
                        instruction = s.instruction.toString()
                    )
                })
            }
            yieldQuantity = recipe.yieldQuantity.toString()
            yieldUnit = recipe.yieldUnit
            active = recipe.active
        }

    }

    fun saveRecipe() {
        if (recipeId == null) {
            saveNewRecipe()
        } else {
            updateRecipe()
        }
    }

    private fun updateRecipe() {
        val id = recipeId ?: return
        if (isSaving) return

        val recipeTitle = title
        val recipeDescription = description
        isSaving = true
        Log.d(
            "Update recipe", "Updating recipe. title=$recipeTitle, desc=$recipeDescription"
        )
        viewModelScope.launch {
            try {
                repository.updateRecipe(
                    CreateRecipeParams(
                        recipe = RecipeInsert(
                            id = id,
                            title = recipeTitle,
                            description = recipeDescription,
                            visibility = visibility,
                            yieldQuantity = yieldQuantity.toDoubleOrNull() ?: 4.0,
                            yieldUnit = yieldUnit,
                            active = active
                        ),
                        ingredients = ingredients.mapIndexed { index, ingredient ->
                            IngredientInsert(
                                name = ingredient.name,
                                quantity = ingredient.quantity.toDoubleOrNull(),
                                unit = ingredient.unit.ifBlank { null },
                                sortOrder = index,
                                notes = ingredient.notes.ifBlank { null }
                            )
                        },
                        steps = steps.mapIndexed { index, step ->
                            StepInsert(
                                instruction = step.instruction,
                                sortOrder = index
                            )
                        }
                    )
                )
            } catch (e: Exception) {
                Log.e("UpdateRecipe", "Error updating recipe in DB", e)
            } finally {
                isSaving = false
            }
        }
    }

    private fun saveNewRecipe() {
        if (isSaving) return

        val recipeTitle = title
        val recipeDescription = description
        isSaving = true
        Log.d(
            "Save recipe", "Saving recipe. title=$recipeTitle, desc=$recipeDescription"
        )
        viewModelScope.launch {
            try {
                val id = repository.createRecipe(
                    CreateRecipeParams(
                        recipe = RecipeInsert(
                            title = recipeTitle,
                            description = recipeDescription,
                            visibility = "private",
                            yieldQuantity = 4.0,
                            yieldUnit = "porsjoner",
                            active = active
                        ),
                        ingredients = ingredients.mapIndexed { index, ingredient ->
                            IngredientInsert(
                                name = ingredient.name,
                                quantity = ingredient.quantity.toDoubleOrNull(),
                                unit = ingredient.unit.ifBlank { null },
                                sortOrder = index,
                                notes = ingredient.notes.ifBlank { null }
                            )
                        },
                        steps = steps.mapIndexed { index, step ->
                            StepInsert(
                                instruction = step.instruction,
                                sortOrder = step.sortOrder
                            )
                        }
                    )
                )
                recipeId = id
            } catch (e: Exception) {
                Log.e(
                    "CreateRecipe",
                    "Error creating and uploading recipe to DB",
                    e
                )
            } finally {
                isSaving = false
            }
        }
    }
}