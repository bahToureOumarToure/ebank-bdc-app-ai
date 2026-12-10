import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/services/auth.service';
import { LoaderComponent } from './shared/components/loader/loader';
import { ToastContainerComponent } from './shared/components/toast-container/toast-container';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LoaderComponent, ToastContainerComponent],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  protected readonly auth = inject(AuthService);
}
