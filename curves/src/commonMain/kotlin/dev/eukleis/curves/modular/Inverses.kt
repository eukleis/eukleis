package dev.eukleis.curves.modular

/**
 * 1/a for each a of [numbers], none of which is 0. It takes one inversion, and three products for
 * each number. [newNumber] makes a number for the results and for the steps between.
 *
 * This is for public numbers: it does not clear the products.
 */
internal fun <E : ModularInteger<E>> inversesOf(numbers: List<E>, newNumber: () -> E): List<E> {
    // First, each entry is the product of all numbers before it.
    val results = List(numbers.size) { newNumber() }
    val product = newNumber()
    product.setToOne()
    for ((index, number) in numbers.withIndex()) {
        results[index].setTo(product)
        product.setToProduct(product, number)
    }
    // From the end on, the inverse of the product up to a number gives the inverse of that number.
    product.setToInverse(product)
    for (index in numbers.indices.reversed()) {
        results[index].setToProduct(results[index], product)
        product.setToProduct(product, numbers[index])
    }
    return results
}
