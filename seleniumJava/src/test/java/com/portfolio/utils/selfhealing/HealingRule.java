package com.portfolio.utils.selfhealing;

import java.util.List;

/**
 * Regla de self-healing: a partir del localizador roto propone localizadores candidatos.
 * El motor valida cada candidato en la pagina, lo puntua y elige el de mayor confianza.
 * Para agregar una regla basta con implementar esta interfaz y registrarla en
 * {@link HealingRules#defaults()}.
 */
public interface HealingRule {

	/** Identificador de la regla (se usa en reportes y en selfhealing.properties). */
	String name();

	List<HealingCandidate> candidates(HealingContext context);
}
