import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { LoadingService } from '../../../core/services/loading.service';

@Component({
  selector: 'app-loader',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (loadingService.isLoading()) {
      <div class="loader-bar" role="status" aria-live="polite" aria-label="Chargement en cours">
        <div class="loader-track"></div>
      </div>
    }
  `,
  styles: `
    .loader-bar {
      position: fixed;
      top: 0;
      left: 0;
      right: 0;
      height: 3px;
      z-index: 1200;
      background: rgba(15, 41, 66, 0.12);
      overflow: hidden;
    }

    .loader-track {
      height: 100%;
      width: 38%;
      background: var(--accent-emerald);
      animation: slide 1.1s infinite ease-in-out;
    }

    @keyframes slide {
      0% {
        transform: translateX(-100%);
      }
      100% {
        transform: translateX(360%);
      }
    }
  `,
})
export class LoaderComponent {
  protected readonly loadingService = inject(LoadingService);
}
