import { ComponentFixture, TestBed } from "@angular/core/testing";

import { RememberDevicesComponent } from "./remember-devices.component";

describe("RememberDevicesComponent", () => {
  let component: RememberDevicesComponent;
  let fixture: ComponentFixture<RememberDevicesComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RememberDevicesComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(RememberDevicesComponent);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it("should create", () => {
    expect(component).toBeTruthy();
  });
});
