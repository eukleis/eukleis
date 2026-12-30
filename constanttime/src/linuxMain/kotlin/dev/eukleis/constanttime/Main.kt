package dev.eukleis.constanttime

/**
 * Without arguments, prints the names of the [cases]. With the name of a case, runs it.
 *
 * With `control` after the name, a branch depends on the last byte of the result. Valgrind has to
 * report that branch. If it does not, it has lost track of the secrets, and a run without a report
 * says nothing about the case.
 */
public fun main(args: Array<String>) {
    if (args.isEmpty()) {
        for (name in cases.keys) println(name)
        return
    }
    val result = cases.getValue(args[0])()
    if (args.getOrNull(1) == "control") {
        if (result.last() > 0) println("above 0") else println("not above 0")
    } else {
        use(result)
    }
}
