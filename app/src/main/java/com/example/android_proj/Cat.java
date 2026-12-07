package com.example.android_proj;

/** Кіт: чотири поля чотирьох різних типів. */
public class Cat {

    private final String name;
    private final int age;            // років
    private final float weight;       // кг
    private final boolean vaccinated; // чи є щеплення

    public Cat(String name, int age, float weight, boolean vaccinated) {
        this.name = name;
        this.age = age;
        this.weight = weight;
        this.vaccinated = vaccinated;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public float getWeight() {
        return weight;
    }

    public boolean isVaccinated() {
        return vaccinated;
    }
}
