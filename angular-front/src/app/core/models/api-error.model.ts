import { HttpErrorResponse } from '@angular/common/http';

export interface ApiError {
  type?: string;
  title: string;
  status: number;
  detail: string;
  instance?: string;
  errors?: Record<string, string>;
}

export function toApiError(error: unknown): ApiError {
  if (isApiError(error)) {
    return error;
  }

  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return {
        title: 'Service indisponible',
        status: 0,
        detail:
          'Impossible de joindre la passerelle API. Vérifiez que les services backend sont démarrés.',
      };
    }

    const body = error.error;
    if (body && typeof body === 'object') {
      const record = body as Record<string, unknown>;
      const rawErrors = record['errors'];
      const fieldErrors =
        rawErrors && typeof rawErrors === 'object'
          ? (rawErrors as Record<string, string>)
          : undefined;
      return {
        type: typeof record['type'] === 'string' ? record['type'] : undefined,
        title:
          typeof record['title'] === 'string'
            ? record['title']
            : defaultTitleForStatus(error.status),
        status: typeof record['status'] === 'number' ? record['status'] : error.status,
        detail:
          typeof record['detail'] === 'string'
            ? record['detail']
            : defaultDetailForStatus(error.status),
        instance: typeof record['instance'] === 'string' ? record['instance'] : undefined,
        errors: fieldErrors,
      };
    }

    return {
      title: defaultTitleForStatus(error.status),
      status: error.status,
      detail: defaultDetailForStatus(error.status),
    };
  }

  if (error instanceof Error) {
    return {
      title: 'Erreur inattendue',
      status: 500,
      detail: error.message,
    };
  }

  return {
    title: 'Erreur inattendue',
    status: 500,
    detail: 'Une erreur technique est survenue.',
  };
}

function isApiError(value: unknown): value is ApiError {
  if (!value || typeof value !== 'object') {
    return false;
  }
  const candidate = value as Partial<ApiError>;
  return (
    typeof candidate.title === 'string' &&
    typeof candidate.status === 'number' &&
    typeof candidate.detail === 'string'
  );
}

function defaultTitleForStatus(status: number): string {
  switch (status) {
    case 401:
      return 'Authentification requise';
    case 403:
      return 'Accès refusé';
    case 404:
      return 'Ressource introuvable';
    case 422:
      return 'Opération impossible';
    default:
      return status >= 500 ? 'Erreur serveur' : 'Requête invalide';
  }
}

function defaultDetailForStatus(status: number): string {
  switch (status) {
    case 401:
      return 'Votre session a expiré ou est manquante. Veuillez vous reconnecter.';
    case 403:
      return "Vous n'avez pas les droits nécessaires pour effectuer cette opération.";
    case 404:
      return "La ressource demandée n'existe pas.";
    default:
      return status >= 500
        ? 'Un service bancaire est momentanément indisponible.'
        : 'Veuillez vérifier les informations saisies.';
  }
}
